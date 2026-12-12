#!/bin/bash
./gradlew :app:installDebug
echo
echo
echo To clear log:
echo "     adb logcat -c"
echo To view log:
echo "     adb logcat --pid=\"$(adb shell pidof -s dev.dogsbody.calendareventfromtext)\""
echo or:
echo "     adb logcat | grep -i calendarevent"
