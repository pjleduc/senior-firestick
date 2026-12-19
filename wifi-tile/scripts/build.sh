#!/bin/zsh
# Gradle-free build of the Wi-Fi tile APK (same toolchain as epico-home).
set -eu
ROOT=${0:A:h}/..
SDK=$HOME/.local/share/android-sdk; BT=$SDK/build-tools/android-15; AJ=$SDK/platforms/android-10/android.jar
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home; export PATH=$JAVA_HOME/bin:$PATH
APP=$ROOT/app; OUT=$ROOT/build; KS=$ROOT/keystore
VC=${VERSION_CODE:-$(date +%y%m%d%H)}
rm -rf $OUT; mkdir -p $OUT/classes $OUT/tools
javac -d $OUT/tools $ROOT/tools/MakeIcon.java && java -Djava.awt.headless=true -cp $OUT/tools MakeIcon $APP/res/mipmap-xhdpi/ic_launcher.png $APP/res/drawable-xhdpi/banner.png
$BT/aapt2 compile --dir $APP/res -o $OUT/res.zip
$BT/aapt2 link -I $AJ --manifest $APP/AndroidManifest.xml --min-sdk-version 25 --target-sdk-version 29 \
  --version-code $VC --version-name 1.0.$VC -o $OUT/unsigned.apk $OUT/res.zip
javac -source 8 -target 8 -bootclasspath $AJ -Xlint:-options -encoding UTF-8 -d $OUT/classes $(find $APP/src -name '*.java')
$BT/d8 --release --min-api 25 --lib $AJ --output $OUT $(find $OUT/classes -name '*.class')
(cd $OUT && zip -q -j unsigned.apk classes.dex)
$BT/zipalign -f -p 4 $OUT/unsigned.apk $OUT/aligned.apk
if [[ ! -f $KS/release.jks ]]; then
  mkdir -p $KS && chmod 700 $KS
  openssl rand -base64 24 | tr -d '\n' > $KS/pass.txt && chmod 600 $KS/pass.txt
  keytool -genkeypair -keystore $KS/release.jks -storepass:file $KS/pass.txt -keypass:file $KS/pass.txt \
    -alias wifitile -keyalg RSA -keysize 2048 -validity 36500 -dname "CN=wifitile, O=senior-firestick" >/dev/null
fi
$BT/apksigner sign --ks $KS/release.jks --ks-pass file:$KS/pass.txt --out $OUT/wifitile.apk $OUT/aligned.apk
$BT/apksigner verify $OUT/wifitile.apk && echo "built $OUT/wifitile.apk versionCode $VC"
