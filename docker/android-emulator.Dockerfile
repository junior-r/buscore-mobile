# Headless Android emulator for local QA of the app (free; needs /dev/kvm on the host).
#   docker build -t buscore-android-emulator -f docker/android-emulator.Dockerfile docker
#   docker run -d --name buscore-emu --device /dev/kvm --network host buscore-android-emulator
#   adb connect is not needed: use `docker exec buscore-emu adb ...`
# --network host: inside the emulator 10.0.2.2 is the host's loopback, where the dev stack listens.
FROM buscore-android-build
ARG SYSTEM_IMAGE="system-images;android-36;google_apis;x86_64"
RUN apt-get update && apt-get install -y --no-install-recommends libpulse0 libgl1 libnss3 libxcomposite1 libxcursor1 \
      libxdamage1 libxi6 libxtst6 libasound2t64 libxkbfile1 libdrm2 libgbm1 libbsd0 && rm -rf /var/lib/apt/lists/* \
 && yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "emulator" "$SYSTEM_IMAGE" >/dev/null \
 && echo no | $ANDROID_HOME/cmdline-tools/latest/bin/avdmanager create avd -n qa -k "$SYSTEM_IMAGE" -d pixel_6 \
 && chmod -R a+rwX $ANDROID_HOME /root
ENV PATH=$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH
CMD ["emulator", "-avd", "qa", "-no-window", "-no-audio", "-no-boot-anim", "-gpu", "swiftshader_indirect", "-no-snapshot", "-camera-back", "none"]
