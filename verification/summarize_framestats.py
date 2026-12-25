#!/usr/bin/env python3
"""Summarize actual Android dumpsys gfxinfo framestats, not a simulation.
Run on a dump taken after reset. Ignore flagged frames / invalid timestamps.
Completion latency is not GPU presentation time; use FrameTimeline for attribution.
"""
import csv, math, sys
from pathlib import Path

def percentile(values, p):
    if not values:
        return None
    return round(sorted(values)[max(0, math.ceil(len(values)*p)-1)], 3)

def summarize(source):
    columns = None
    elapsed, overruns = [], []
    ignored = 0
    for line in source.splitlines():
        cells = next(csv.reader([line.strip()]))
        if cells and cells[0] == "Flags":
            columns = [c.strip() for c in cells]
            continue
        if columns is None or not cells or len(cells) < len(columns):
            continue
        try:
            row = {k: int(v) for k, v in zip(columns, cells) if k and v}
        except ValueError:
            continue
        if row.get("Flags") != 0:
            ignored += 1
            continue
        start, end = row.get("IntendedVsync",0), row.get("FrameCompleted",0)
        if not (0 < start < end < 2**63-1):
            ignored += 1
            continue
        elapsed.append((end-start)/1e6)
        deadline = row.get("FrameDeadline", 0)
        if start < deadline < 2**63-1:
            overruns.append((end-deadline)/1e6)
    def quantiles(samples):
        return {f"P{int(p*100)}": percentile(samples,p) for p in (.50,.95,.99)}
    return {
        "valid_frames": len(elapsed), "ignored_flagged_or_invalid": ignored,
        "completion_latency_ms": quantiles(elapsed),
        "deadline_samples": len(overruns), "deadline_overrun_ms": quantiles(overruns),
        "deadline_miss_percentage": round(100*sum(v>0 for v in overruns)/len(overruns), 3) if overruns else None,
    }

if __name__ == "__main__":
    import json
    if len(sys.argv) != 2:
        raise SystemExit("usage: summarize_framestats.py framestats.txt")
    print(json.dumps(summarize(Path(sys.argv[1]).read_text()), indent=2))
