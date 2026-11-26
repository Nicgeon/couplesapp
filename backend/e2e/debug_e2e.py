"""Debug-Werkzeug gegen ein laufendes Backend und dieselbe Datenbank: BASE_URL=… DB_URL=… DB_USER=… DB_PASSWORD=… python3 e2e/debug_e2e.py
(im Ordner backend, nach `gradle shadowJar`; legt Wegwerf-Konten an). Ruft `java -jar build/libs/*-all.jar debug …` auf und prüft, was die App danach sieht."""
import glob, json, os, subprocess, sys, uuid, urllib.request, urllib.error
BASE=os.environ.get("BASE_URL","http://localhost:8080").rstrip("/"); sfx=uuid.uuid4().hex[:8]; IP={"X-Forwarded-For": f"10.9.{int(sfx[:2],16)}.{int(sfx[2:4],16)%250+1}"}
F=[]
def req(m,p,t=None,b=None):
    h={"Accept":"application/json",**IP}; d=None
    if b is not None: d=json.dumps(b).encode(); h["Content-Type"]="application/json"
    if t: h["Authorization"]="Bearer "+t
    r=urllib.request.Request(BASE+p,data=d,method=m,headers=h)
    try:
        with urllib.request.urlopen(r,timeout=30) as x: return x.status,json.loads(x.read() or b"null")
    except urllib.error.HTTPError as e: return e.code,None
def chk(n,c,i=""):
    print(("PASS " if c else "FAIL ")+n+("" if c else f" [{str(i)[:300]}]"))
    if not c: F.append(n)
mails=[f"dbg-{i}-{sfx}@test.invalid" for i in (1,2)]
toks=[]
for m in mails:
    s,r=req("POST","/auth/register",b={"email":m,"password":"Kaffee-am-Morgen","displayName":"D"}); assert s==201,r; toks.append(r["token"])
_,inv=req("POST","/pairing/invite",toks[0]); req("POST","/pairing/join",toks[1],{"code":inv["code"]})
s,pet=req("POST","/pet",toks[0],{"name":"Mimi","species":"cat"})
if s>=400: s,pet=req("GET","/pet",toks[0])
env=dict(os.environ)
JAR=sorted(glob.glob("build/libs/*-all.jar"))[-1]
def dbg(*a, on=True):
    e=dict(env)
    if on: e["DEBUG_TOOLS"]="true"
    p=subprocess.run(["java","-jar",JAR,"debug",*a],capture_output=True,text=True,env=e)
    return p.returncode, p.stdout
code,out=dbg("status","--couple",mails[0],on=False); chk("ohne DEBUG_TOOLS: Abbruch mit Code 2",code==2 and "DEBUG_TOOLS" in out,out)
code,out=dbg("status","--couple",mails[0]); chk("status läuft",code==0 and "Haustier" in out and "Streak" in out,out)
code,out=dbg("pet","--couple",mails[1],"--status","hungry","--hunger","12","--happiness","40")
s,p=req("GET","/pet",toks[0]); chk("pet hungry: App sieht HUNGRY und die Werte",code==0 and p["status"]=="HUNGRY" and p["hunger"]==12 and p["happiness"]==40,(out,p))
code,out=dbg("pet","--couple",mails[0],"--status","away")
s,p=req("GET","/pet",toks[0]); chk("pet away: App sieht AWAY",p["status"]=="AWAY",p)
code,out=dbg("tick","--only","pets"); chk("tick pets läuft",code==0 and "Haustier und Streak melden" in out,out)
code,out=dbg("pet","--couple",mails[0],"--status","ok","--ready")
s,p=req("GET","/pet",toks[0]); chk("pet ok: Tier wieder da",p["status"]=="OK",p)
# Wachstum: ein neues Tier ist ein Baby von 0 Tagen; Phase und Alter setzen; Hineinwachsen mit dem Tick (Moment in der Zeitleiste, Eintrag im Verlauf)
chk("neues Tier: Baby, 0 Tage",p.get("phase")==0 and p.get("ageDays")==0,p)
code,out=dbg("pet","--couple",mails[0],"--phase","adult","--age","40")
s,p=req("GET","/pet",toks[1]); chk("pet --phase adult --age 40: App sieht Erwachsen und 40 Tage",code==0 and p["phase"]==2 and p["ageDays"]==40,(out,p))
code,out=dbg("pet","--couple",mails[0],"--grow-into","old")
code2,out2=dbg("tick","--only","pets")
s,p=req("GET","/pet",toks[0]); chk("--grow-into old und tick: das Tier ist alt",code==0 and code2==0 and p["phase"]==3,(out,out2,p))
s,h=req("GET","/pet/history",toks[0]); chk("Verlauf: gewachsen",any(i["kind"]=="pet_grew" for i in h["items"]),h)
s,m=req("GET","/moments",toks[1]); chk("Zeitleiste: Moment gewachsen (Phase 3)",any(x["kind"]=="pet" and x.get("code")=="grew" and x.get("n")==3 for x in m["items"]),m)
code,out=dbg("status","--couple",mails[0]); chk("status nennt das Wachstum",code==0 and "Wachstum" in out and "Alt" in out,out)
code,out=dbg("pet","--couple",mails[0],"--phase","alt"); chk("unbekannte Phase: Fehler",code==1 and "Unbekannte Phase" in out,out)
for state,cur,wilt,crumb in (("ok",12,0,False),("open",12,0,False),("wilt1",12,1,False),("wilt2",12,2,False),("crumbled",0,0,True)):
    code,out=dbg("streak","--couple",mails[0],"--days","12","--state",state)
    s,st=req("GET","/streak",toks[1])
    chk(f"streak {state}: App sieht {cur} Tage, welk {wilt}, zerfallen {crumb}",code==0 and st["current"]==cur and st["wilt"]==wilt and st["crumbled"]==crumb,(out,st))
code,out=dbg("streak","--couple",mails[0],"--days","3","--state","open","--today",mails[1])
s,st=req("GET","/streak",toks[0]); chk("--today: nur eine Person hat heute etwas getan",code==0 and st["current"]==3 and "heute erledigt" in out and "heute offen" in out,(out,st))
code,out=dbg("tick","--skip","decay,codes"); chk("tick mit --skip",code==0 and "Haustier-Werte senken" not in out and "Countdowns" in out,out)
code,out=dbg("tick","--only","gibtsnicht"); chk("unbekannte Arbeit: Fehler",code==1 and "Unbekannte Arbeit" in out,out)
code,out=dbg("streak","--couple","niemand@test.invalid","--days","2"); chk("unbekannte Mail: Fehler",code==1 and "Kein Konto" in out,out)
print(f"\n{len(F)} Fehler"); sys.exit(1 if F else 0)
