-- Frame-phase and main-traversal detail, no hard-coded process ID.
WITH nav AS (
 SELECT s.ts FROM slice s JOIN thread_track tt ON s.track_id=tt.id JOIN thread t USING(utid)
 WHERE t.upid IN (SELECT upid FROM process WHERE name='com.aistra.hail.freezehold.stable72') AND s.name='Bifrost:primary-navigation'
), exp AS (SELECT upid,surface_frame_token,MAX(ts+dur) deadline FROM expected_frame_timeline_slice WHERE upid IN (SELECT upid FROM process WHERE name='com.aistra.hail.freezehold.stable72') AND dur>0 GROUP BY upid,surface_frame_token),
frames AS (SELECT a.*, (a.ts+a.dur-exp.deadline)/1e6 overrun,
 CASE WHEN EXISTS(SELECT 1 FROM nav WHERE a.ts>=nav.ts AND a.ts<nav.ts+300000000) THEN 'nav' ELSE 'outside' END phase FROM actual_frame_timeline_slice a JOIN exp USING(upid,surface_frame_token) WHERE a.upid IN (SELECT upid FROM process WHERE name='com.aistra.hail.freezehold.stable72') AND a.dur>0)
SELECT phase,COUNT(*) n, SUM(overrun>0) positive_overrun, ROUND(PERCENTILE(overrun,95),3) p95_overrun,
 SUM(on_time_finish=0) late_finish, SUM(present_type='Late Present') late_present, SUM(dur>=8333333) at_or_above_8_33ms FROM frames GROUP BY phase;
WITH main_frames AS (
 SELECT s.id,s.ts,s.dur,s.track_id,s.depth FROM slice s JOIN thread_track tt ON s.track_id=tt.id JOIN thread t USING(utid)
 WHERE t.upid IN (SELECT upid FROM process WHERE name='com.aistra.hail.freezehold.stable72') AND t.is_main_thread=1 AND s.name GLOB 'Choreographer#doFrame*' AND s.dur>0
 AND NOT EXISTS (SELECT 1 FROM slice parent WHERE parent.id=s.parent_id AND parent.name GLOB 'Choreographer#doFrame*')
 ORDER BY s.dur DESC LIMIT 12
)
SELECT ROUND(f.dur/1e6,3) frame_ms,
 ROUND(MAX(CASE WHEN s.name='measure' THEN s.dur END)/1e6,3) measure_max_ms,
 ROUND(MAX(CASE WHEN s.name='layout' THEN s.dur END)/1e6,3) layout_max_ms,
 ROUND(MAX(CASE WHEN s.name='RV OnLayout' THEN s.dur END)/1e6,3) rv_layout_ms,
 ROUND(MAX(CASE WHEN s.name='AndroidOwner:onMeasure' THEN s.dur END)/1e6,3) compose_measure_ms,
 ROUND(MAX(CASE WHEN s.name='Compose:recompose' THEN s.dur END)/1e6,3) compose_recompose_ms,
 SUM(CASE WHEN s.name='RV CreateView' THEN 1 ELSE 0 END) create_rows
 FROM main_frames f JOIN slice s ON s.track_id=f.track_id AND s.ts>=f.ts AND s.ts+s.dur<=f.ts+f.dur AND s.depth>f.depth GROUP BY f.id ORDER BY f.dur DESC;
