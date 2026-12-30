#!/data/data/com.termux/files/usr/bin/bash
set -eu
umask 077
for tool in adb python; do
 command -v "$tool" >/dev/null || { echo "Run pkg install android-tools python and try again."; exit 1; }
done
read -rp "Phone Wireless debugging CONNECTION port (digits only): " port
[[ $port =~ ^[1-9][0-9]{3,4}$ && $port != 5555 && $port -le 65535 ]] || { echo "Use your phone's main Wireless debugging screen."; exit 1; }
phone=127.0.0.1:$port
adb -P 5038 connect "$phone"
device(){ adb -P 5038 -s "$phone" "$@"; }
[[ $(device get-state) == device ]] || { echo "Check pairing and the current connection port."; exit 1; }
[[ $(device shell getprop ro.build.characteristics) != *tv* ]] || exit 1
device shell pm path com.roblox.client | grep '^package:' >/dev/null || { echo "Roblox isn't visible to ADB."; exit 1; }
echo "Start Roblox sharing in Mireu 0.12.20 first. Leave Customize presence on Automatic."
echo "Open Roblox and join a game now. Ctrl+C ends the helper. No raw log is saved."
python -u - "$phone" <<'PY'
import re,sys,time,subprocess,urllib.parse
def shell(*args):
 try:
  r=subprocess.run(['adb','-P','5038','-s',sys.argv[1],'shell',*args],capture_output=True,timeout=8)
  if r.returncode==0:return r.stdout.decode(errors='replace')
 except subprocess.TimeoutExpired:pass
 return None
def send(pair):
    reply=shell('am','broadcast','--user','current','--receiver-registered-only',
        '-a','app.presence.ROBLOX_TEST','-p','app.presence','--es','place',pair[0],'--es','universe',pair[1])
    return 'result=19' in (reply or '')
def signals(lines):
    for line in lines:
        text=urllib.parse.unquote(line[:6000]).replace('\\','')
        if re.search(r'(?i)\b(?:leaveGame|leaving game|game disconnected|onGameLeave|game left|onGameLeft|onGameDisconnected|leaveGameComplete|returned to home|returning to app shell|game shutdown complete)\b',text):
            yield 'exit',''
            continue
        for key,val in re.findall(r'(?i)\b(place[_ ]?id|universe[_ ]?id)["\s:=\x27]+([1-9]\d{0,17})\b',text):
            yield ('p' if key.lower().startswith('p') else 'u'),val
        for val in re.findall(r'(?i)\broblox\.com/games/([1-9]\d{0,17})\b',text):
            yield 'p',val
def update(lines,seen,pair,now):
    for line in lines:
        at=float(line.split()[0])
        for key,val in signals([line]):
            if key=='exit':
                seen.clear()
                pair=None
                # Ignore trailing metadata about the session that just ended.
                break
            if now-at<=8:
                seen[key]=(val,at)
    if all(k in seen and 0<=now-seen[k][1]<=8 for k in ('p','u')):
        pair=(seen['p'][0],seen['u'][0])
        seen.clear()
    return pair

def stamp():
    value=(shell('date','+%s') or '').strip()
    if not value.isdigit():sys.exit("Lost ADB connection. Recheck Wireless debugging.")
    return value+'.000'
def run():
    cursor=stamp()
    misses=0
    oldpid=None
    pair=None
    last=0
    seen={}
    while True:
        time.sleep(2)
        pid=(shell('pidof','com.roblox.client') or '').split()
        if not pid or not pid[0].isdigit() or pid[0]!=oldpid:
            if pair:send(('0','0'))
            seen.clear();pair=None
            oldpid=pid[0] if pid else None
            if not oldpid:
                cursor=stamp()
                continue
        raw=shell('logcat','-b','main','-d','-v','epoch','--pid='+oldpid,'-t',cursor)
        if raw is None:sys.exit("Cannot read Roblox log. Check your ADB connection.")
        lines=[l for l in raw.splitlines() if re.match(r'^\s*\d{9,}\.\d+',l) and float(l.split()[0])>float(cursor)]
        if lines:cursor=lines[-1].split()[0]
        now=time.monotonic()
        if lines:
            new=update(lines,seen,pair,time.time())
            if pair!=new:
                if not new:
                    send(('0','0'))
                    print("Left experience. Waiting for next join.")
                else:
                    print('Candidate place',new[0],'universe',new[1])
                pair=new;last=0;misses=0
        if pair and (not last or now-last>=10):
            acts=shell('dumpsys','activity','activities','com.roblox.client') or ''
            front=any('com.roblox.client' in l and re.search(r'(?i)resumedactivity|topresumed|mfocusedapp|mresumed',l) for l in acts.splitlines())
            misses=0 if front else misses+1
            if misses in (1,2):continue
            if not front:
                send(('0','0'));pair=None;seen.clear()
                print("Roblox no longer confirmed in foreground. Waiting for next join.")
                continue
            if not send(pair):
                print("No acknowledgement. Check Mireu version and Start sharing.")
                pair=None
            elif not last:print("Mireu received IDs. Check Discord after the lookup.")
            last=now
try:run()
except KeyboardInterrupt:print("Stopping.")
finally:send(('0','0'))
PY
