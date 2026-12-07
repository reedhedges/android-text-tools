#!/bin/bash
./gradlew :app:installDebug
adb shell am start -D -n dev.androidtexttools.calendarevent/.MainActivity
sleep 2
PID=$(adb shell pidof -s dev.androidtexttools.calendarevent | tr -d '\r')
adb forward tcp:8700 jdwp:$PID
jdb -attach localhost:8700
