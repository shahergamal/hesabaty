# بيبني ملف التطبيق (APK) وبعدين يعرضه للتنزيل من صفحة بسيطة
FROM eclipse-temurin:17-jdk AS build
ENV ANDROID_HOME=/opt/android-sdk
ENV ANDROID_SDK_ROOT=/opt/android-sdk
RUN apt-get update && apt-get install -y --no-install-recommends unzip wget && rm -rf /var/lib/apt/lists/*
RUN mkdir -p $ANDROID_HOME/cmdline-tools && cd /tmp \
 && wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -O tools.zip \
 && unzip -q tools.zip -d $ANDROID_HOME/cmdline-tools \
 && mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest \
 && rm tools.zip
RUN yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses > /dev/null \
 && $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools" > /dev/null
# مفتاح توقيع ثابت عشان كل نسخة جديدة تتثبت فوق القديمة من غير ما البيانات تضيع
ARG DEBUG_KEYSTORE_B64
RUN mkdir -p /root/.android && if [ -n "$DEBUG_KEYSTORE_B64" ]; then echo "$DEBUG_KEYSTORE_B64" | base64 -d > /root/.android/debug.keystore; fi
WORKDIR /src
COPY . .
RUN chmod +x gradlew && ./gradlew assembleDebug --no-daemon --stacktrace

FROM busybox:stable
COPY --from=build /src/app/build/outputs/apk/debug/app-debug.apk /www/hesabaty.apk
COPY download.html /www/index.html
COPY httpd.conf /etc/httpd.conf
EXPOSE 8080
CMD ["sh", "-c", "httpd -f -v -c /etc/httpd.conf -p ${PORT:-8080} -h /www"]
