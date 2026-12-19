#!/data/data/com.termux/files/usr/bin/bash
# Ek command me classes.dex banata hai. Download folder ki sabse nayi .java file leta hai.
# Chalao:  bash ~/build.sh          (ya  bash ~/build.sh /sdcard/Download/Naam.java)
set -e
F="${1:-$(ls -t /sdcard/Download/*.java 2>/dev/null | head -1)}"
[ -f "$F" ] || { echo "Download me .java file nahi mili"; exit 1; }
[ -f ~/android.jar ] || { echo "~/android.jar nahi mila"; exit 1; }
PK=$(grep -m1 '^package ' "$F" | sed 's/package \(.*\);.*/\1/')
CLS=$(basename "$F" .java)
D="$HOME/jw/$(echo "$PK" | tr . /)"
mkdir -p "$D"
cp "$F" "$D/$CLS.java"
cd ~/jw
rm -rf out classes.dex
mkdir out
ecj -cp ~/android.jar -d out "$D/$CLS.java"
dx --dex --output=classes.dex out
cp classes.dex /sdcard/Download/classes.dex
echo "Ho gaya: /sdcard/Download/classes.dex ($CLS)"
