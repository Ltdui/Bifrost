# Byfrost Hold Preview 65
This version supersedes the older preview notes. Hold the Home snowflake to freeze eligible managed apps immediately, including whitelisted apps. Tap to exclude whitelisted apps. Force Stop has no Undo.
Build with JDK 21 and Android SDK 37 from this directory.

    ./gradlew :app:assembleRelease -PfrostHoldPreview=true

The preview uses com.aistra.hail.freezehold. No signing key is included. A locally generated debug key cannot update an installation signed with another key.
