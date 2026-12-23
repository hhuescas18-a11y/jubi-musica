#!/bin/bash
# Prueba en un celular virtual (Android 14) con la versión final revuelta (R8) y firmada con la llave oficial.
PKG=com.vidayretiroconh.jubimusica
mkdir -p celu
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb install -r app-prueba.apk > celu/instalar.txt 2>&1
cat celu/instalar.txt
adb logcat -c

echo "== 1. Autoprueba (karaoke con IA, reproductor de 4 canales, barras) =="
adb shell am start -W -n $PKG/.MainActivity --ez autoprueba true
for i in $(seq 1 150); do adb logcat -d -s JUBI_AUTOPRUEBA:W | grep -q "FIN" && break; sleep 2; done
adb logcat -d -s JUBI_AUTOPRUEBA:* > celu/autoprueba.txt
cat celu/autoprueba.txt
sleep 2
adb exec-out screencap -p > celu/01_despues_de_autoprueba.png

echo "== 2. Robot de miles de toques al azar (monkey) =="
for k in 1 2 3 4 5 6 7 8; do
  adb shell monkey -p $PKG --pct-syskeys 0 --pct-appswitch 0 --throttle 120 -s $k -v 600 >> celu/monkey.txt 2>&1
  adb exec-out screencap -p > celu/02_monkey_$k.png
  adb shell pidof $PKG > /dev/null || echo "!! la app no estaba viva después de la tanda $k" | tee -a celu/monkey.txt
  adb shell am start -n $PKG/.MainActivity > /dev/null 2>&1
  sleep 2
done
grep -E "Events injected|Monkey aborted|CRASH|NOT RESPONDING" celu/monkey.txt | tee celu/monkey_resumen.txt

echo "== 3. Seguridad: una copia firmada por otra persona NO debe abrir =="
keytool -genkeypair -keystore /tmp/falsa.jks -storepass falsa123 -keypass falsa123 -alias falsa -keyalg RSA -keysize 2048 -validity 1 -dname "CN=Pirata" > /dev/null 2>&1
APKSIGNER=$(ls $ANDROID_HOME/build-tools/*/apksigner | sort -V | tail -1)
$APKSIGNER sign --ks /tmp/falsa.jks --ks-pass pass:falsa123 --out /tmp/pirata.apk app-prueba.apk
adb logcat -d > celu/logcat_antes_de_pirata.txt
adb uninstall $PKG > /dev/null
adb install /tmp/pirata.apk >> celu/instalar.txt 2>&1
adb shell am start -W -n $PKG/.MainActivity
sleep 4
adb exec-out screencap -p > celu/03_copia_pirata.png

adb logcat -d > celu/logcat_completo.txt
grep -E " E AndroidRuntime" celu/logcat_completo.txt > celu/fallas.txt || true
grep -E "ANR in $PKG" -A3 celu/logcat_completo.txt >> celu/fallas.txt || true
echo "== Fallas encontradas =="
cat celu/fallas.txt
echo "(fin)"
