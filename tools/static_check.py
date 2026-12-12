#!/usr/bin/env python3
"""Pemeriksaan statis tanpa compiler. Jalankan dari root proyek:  python3 tools/static_check.py
Memeriksa: keseimbangan kurung, impor internal, API ViewModel yang dipakai UI, field UiState,
referensi lama, kelas di manifest, dan kontrak aplikasi <-> rom/init/hsr.rc.
BUKAN pengganti kompilasi."""
import re,glob,os,sys
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','app/src/main/kotlin/com/hsr/isertoolkit'))
root='.'
files=glob.glob('**/*.kt',recursive=True)
src={f:open(f).read() for f in files}

def strip(s):
    s=re.sub(r'/\*.*?\*/','',s,flags=re.S)
    s=re.sub(r'//[^\n]*','',s)
    s=re.sub(r'"(?:[^"\\\n]|\\.)*"','""',s)
    s=re.sub(r"'(?:[^'\\\n]|\\.)'","''",s)
    return s
bad=0
# 1. keseimbangan
for f,s in src.items():
    t=strip(s)
    for a,b in ('()','{}','[]'):
        if t.count(a)!=t.count(b):
            print("TIDAK SEIMBANG",f,a,b,t.count(a),t.count(b)); bad+=1
# 2. deklarasi top-level & anggota nama
decl={}
for f,s in src.items():
    pkg=re.search(r'^package ([\w.]+)',s,re.M).group(1)
    for m in re.finditer(r'^(?:private |internal |public )?(?:data |sealed |enum |abstract |open )?(?:class|object|interface) (\w+)',s,re.M): decl[pkg+'.'+m.group(1)]=f
    for m in re.finditer(r'^(?:private |internal )?(?:suspend )?(?:fun|val|var|const val) (?:[\w.<>?]+\.)?(\w+)',s,re.M): decl[pkg+'.'+m.group(1)]=f
# 3. impor internal
for f,s in src.items():
    for m in re.finditer(r'^import (com\.hsr\.isertoolkit\.[\w.]+)(?:\.\*)?$',s,re.M):
        imp=m.group(1)
        if imp.endswith('.R'): continue
        if imp not in decl and not any(k.startswith(imp+'.') for k in decl):
            print("IMPOR TAK ADA",f,imp); bad+=1
# 4. VM api yang dipakai UI
vm=src['MainViewModel.kt']
vmfuns=set(re.findall(r'fun (\w+)',vm))|set(re.findall(r'val (\w+)',vm))
for f,s in src.items():
    if not f.startswith('ui/'): continue
    for m in re.finditer(r'\bvm\.(\w+)',s):
        n=m.group(1)
        # VM fitur lain punya api sendiri; lewati bila file memakai viewModel() khusus
        if f in ('ui/PerformanceScreens.kt','ui/SystemScreens.kt'): continue
        if n not in vmfuns: print("VM API TAK ADA",f,n); bad+=1
# 5. field UiState
ui=re.search(r'data class UiState\((.*?)\n\)',vm,re.S).group(1)
fields=set(re.findall(r'val (\w+)',ui))
env=re.search(r'data class EnvStatus\((.*?)\n\)',vm,re.S).group(1)
efields=set(re.findall(r'val (\w+)',env))
for f,s in src.items():
    if not f.startswith('ui/'): continue
    for m in re.finditer(r'(?<![.\w])state\.(\w+)',s):
        if m.group(1) not in fields: print("UiState FIELD TAK ADA",f,m.group(1)); bad+=1
    for m in re.finditer(r'\benv\.(\w+)',s):
        if m.group(1) not in efields: print("EnvStatus FIELD TAK ADA",f,m.group(1)); bad+=1
# 6. referensi lama
for f,s in src.items():
    for w in ('HSRTheme','themeById','AppThemes','LiquidDock','ToggleCard(','ScreenTitle('):
        if w in s: print("REFERENSI LAMA",f,w); bad+=1
# 7. manifest vs kelas
man=open('../../../../AndroidManifest.xml').read()
rc=open('../../../../../../../rom/init/hsr.rc').read()
for m in re.finditer(r'android:name="\.(\w[\w.]*)"',man):
    cls=m.group(1).split('.')[-1]
    if cls=='LauncherAlias': continue
    if not any(re.search(r'class '+cls+r'\b',s) for s in src.values()): print("KELAS MANIFEST TAK ADA",cls); bad+=1
# 8. kontrak hsr.rc
names=set(re.findall(r'(?:request|requestArgs)\(\s*"(\w+)"',"\n".join(src.values())))
tw=src['data/Tweaks.kt']
names|=set(re.findall(r'propTweak\(\s*"(\w+)"',tw))|set(re.findall(r'Triple\("(\w+)"',tw))
for n in sorted(names):
    if f"sys.hsr.req.{n}" not in rc: print("BLOK RC TAK ADA untuk",n); bad+=1
args={"cpu":[f"{k}{p}" for k in ("gov","min","max","lo") for p in range(8)],
      "color":["on"]+[f"m{i}" for i in range(16)],"charge":["limit","start","bypass"],"thermalcap":["temp"]}
known=re.search(r'KNOWN = listOf\((.*?)\)',src['core/IoTuner.kt'],re.S).group(1)
args["io"]=re.findall(r'"(\w+)"',known)
for n,ks in args.items():
    for k in ks:
        if f"sys.hsr.arg.{n}.{k}}}" not in rc: print("ARG RC TAK ADA",n,k); bad+=1
print("masalah:",bad)
