# Free, containerized Android toolchain for hosts without a JDK / Android SDK.
#   docker build -t buscore-android-build -f docker/android-build.Dockerfile docker
#   docker run --rm -u "$(id -u):$(id -g)" -v "$PWD":/workspace -v buscore-gradle:/gradle \
#     buscore-android-build ./gradlew check assembleDebug
FROM eclipse-temurin:21-jdk@sha256:8ad118b146aa92da815b576441acd6b42b38236797ad0b6edc8c200b85bb0734
ARG CMDLINE_TOOLS=13114758
ARG PLATFORM=android-37.2
# AGP 9.5 default; baked in so builds do not download it every run (also gives aapt2/apksigner).
ARG BUILD_TOOLS=36.0.0
ENV ANDROID_HOME=/opt/android-sdk GRADLE_USER_HOME=/gradle
# Debug keystore in the persistent Gradle volume: same signature across container runs (otherwise
# every build is a different app for Android and cannot update the installed one).
ENV ANDROID_USER_HOME=/gradle/android-user-home
RUN apt-get update && apt-get install -y --no-install-recommends unzip curl && rm -rf /var/lib/apt/lists/* \
 && mkdir -p $ANDROID_HOME/cmdline-tools \
 && curl -fsSL -o /tmp/tools.zip "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS}_latest.zip" \
 && unzip -q /tmp/tools.zip -d $ANDROID_HOME/cmdline-tools && mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest \
 && rm /tmp/tools.zip \
 && yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses >/dev/null \
 && $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "platforms;${PLATFORM}" "platform-tools" "build-tools;${BUILD_TOOLS}" >/dev/null \
 && chmod -R a+rwX $ANDROID_HOME && mkdir -p /gradle && chmod 777 /gradle
WORKDIR /workspace
