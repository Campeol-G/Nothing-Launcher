#!/bin/bash
# Liga o Shizuku por ADB.
#
# O servidor do Shizuku morre a cada reinicio do aparelho, e a tela de apps
# recentes do Nothing Launcher depende dele. O caminho usual (o app "Shizuku
# tools", com um start.sh) nao esta mais em circulacao; o jeito que sobrou e
# rodar o binario do proprio Shizuku instalado, que fica na pasta nativa dele
# e sobe o servidor com app_process.
#
# Uso: ./shizuku.sh [serial_do_aparelho]
set -e

PKG=moe.shizuku.privileged.api

# Escolhe o aparelho. Sem argumento, vale o unico USB conectado: o wireless
# debugging aparece duplicado na lista, com o mesmo aparelho em dois
# transportes, e o adb recusa rodar sem -s nesse caso.
SERIAL="$1"
if [ -z "$SERIAL" ]; then
  SERIAL=$(adb devices -l | awk '$2=="device"{print $1}' | grep -v '^adb-' | head -1)
  [ -z "$SERIAL" ] && { echo "ERRO: nenhum aparelho USB conectado" >&2; exit 1; }
fi
ADB=(adb -s "$SERIAL")

# O caminho do apk: pm path e o jeito limpo. Em aparelhos com Secure Folder o
# pm path sem --user falha, entao o dumpsys fica de reserva.
APK=$("${ADB[@]}" shell pm path "$PKG" 2>/dev/null | tr -d '\r' | sed -n 's/^package://p' | head -1)
[ -z "$APK" ] && APK=$("${ADB[@]}" shell dumpsys package "$PKG" 2>/dev/null | tr -d '\r' | sed -n 's/.*codePath=//p' | head -1)
[ -z "$APK" ] && { echo "ERRO: o Shizuku nao esta instalado ($PKG)" >&2; exit 1; }

# O binario do starter, na pasta nativa do app.
LIBDIR=$("${ADB[@]}" shell dumpsys package "$PKG" 2>/dev/null | tr -d '\r' | sed -n 's/.*\(legacyNativeLibraryDir\|nativeLibraryDir\)=//p' | head -1)
LIB=$("${ADB[@]}" shell "ls $LIBDIR/*/libshizuku.so 2>/dev/null" | tr -d '\r' | head -1)

# Se o app guardou as libs dentro do apk em vez de extrair, tira de la e manda
# para /data/local/tmp.
if [ -z "$LIB" ]; then
  echo "lib nativa nao extraida; tirando do apk"
  TMP=$(mktemp -d)
  trap 'rm -rf "$TMP"' EXIT
  "${ADB[@]}" pull "$APK" "$TMP/shizuku.apk" >/dev/null
  ABI=$("${ADB[@]}" shell getprop ro.product.cpu.abi | tr -d '\r')
  unzip -o -q "$TMP/shizuku.apk" "lib/$ABI/libshizuku.so" -d "$TMP"
  "${ADB[@]}" push "$TMP/lib/$ABI/libshizuku.so" /data/local/tmp/libshizuku.so >/dev/null
  "${ADB[@]}" shell chmod 755 /data/local/tmp/libshizuku.so
  LIB=/data/local/tmp/libshizuku.so
fi

echo "starter: $LIB"
echo "apk:    $APK"
echo "comando: adb shell \"$LIB --apk=$APK\""

"${ADB[@]}" shell "$LIB --apk=$APK"

sleep 1
if "${ADB[@]}" shell ps -A 2>/dev/null | grep -q shizuku_server; then
  echo "Shizuku no ar"
else
  echo "ERRO: o servidor do Shizuku nao subiu" >&2
  exit 1
fi
