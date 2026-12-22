# usage: go.sh <out> <level> <compiler jars in front> <program jars in front>
C="$3:$(ls /tmp/tvj/*.jar | paste -sd:)"
mkdir -p $1 /tmp/nan/rc; javac -nowarn -cp "$C" -d /tmp/nan/rc /tmp/nan/Run.java 2>/dev/null
java -cp "/tmp/nan/rc:$C" Run Lib $1 $2 /tmp/lb/out "$4:/tmp/lb/out:$(ls /tmp/tvj/*.jar | paste -sd:)" 2>&1 | grep -v Picked | head -8
ls -la $1
