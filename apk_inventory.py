import pathlib, zipfile, re, struct, collections, subprocess, tempfile, hashlib
build = pathlib.Path('app/build/outputs')
mapping = {}
with (build/'mapping/fullRelease/mapping.txt').open() as f:
    for line in f:
        if line[0] not in ' #\t' and ' -> ' in line:
            orig, name = line.strip()[:-1].split(' -> ',1)
            mapping[name] = orig
groups = 'supporter|memberaccess|donation playbackissuereport|playbackreport simkl mdblist cloudstream|nicehttp|lagradost quickjs|plugin sentry debugsettings|diagnostic supabase|ktor mediaserver|jellyfin|emby debrid|premiumize torrent|nuvio.engine mpv jackson jsoup okhttp|okio kotlin\\.|kotlinx.coroutines media3 nuvio.tv'.split()
sizes = collections.Counter()
classes = collections.Counter()
def dex(b):
    u=lambda i: struct.unpack_from('<I',b,i)[0]
    def leb():
        nonlocal p
        v=shift=0
        while True:
            x=b[p];p+=1
            v|=(x&127)<<shift
            if x<128:return v
            shift+=7
    for i in range(u(96)):
        start=u(100)+32*i
        p=u(u(60)+4*u(u(68)+4*u(start)))
        leb()
        name=b[p:b.index(0,p)].decode('utf8','replace')[1:-1].replace('/','.')
        orig=mapping.get(name,name).lower()
        g=next((s for s in groups if re.search(s,orig)), 'other')
        classes[g]+=1
        p=u(start+24)
        if not p:continue
        sf,inf,dm,vm=leb(),leb(),leb(),leb()
        for _ in range(sf+inf):leb();leb()
        for _ in range(dm+vm):
            leb();leb();off=leb()
            if off:sizes[g]+=u(off+12)*2
for path in sorted((build/'apk/full/release').glob('*.apk')):
    with zipfile.ZipFile(path) as z:
        print('AUDIT APK',path.name,path.stat().st_size)
        universal='universal' in path.name
        totals=collections.defaultdict(lambda:[0,0,0])
        for e in z.infolist():
            n=e.filename
            group=n.split('/')[1] if n.startswith('lib/') else 'dex' if n.endswith('.dex') else 'assets' if n.startswith('assets/') else 'arsc' if n=='resources.arsc' else 'res' if n.startswith('res/') else 'other'
            t=totals[group]
            t[0]+=e.compress_size;t[1]+=e.file_size;t[2]+=1
            if universal and group=='dex':dex(z.read(n))
            if universal and n.endswith('.so'):
                with tempfile.NamedTemporaryFile() as tmp:
                    tmp.write(z.read(n));tmp.flush()
                    deps=re.findall(r'Shared library: \[(.*?)\]',subprocess.check_output(['readelf','-d',tmp.name],text=True))
                    print('AUDIT SO',n,e.compress_size,e.file_size,','.join(deps))
            if universal and group=='assets' and e.file_size>50000: print('AUDIT ASSET',n,e.compress_size,e.file_size)
        for k,v in totals.items():print('AUDIT GROUP',k,*v)
        print('AUDIT OVERHEAD',path.stat().st_size-sum(v[0] for v in totals.values()))
for g in classes: print('AUDIT DEX',g,classes[g],sizes[g])
for report in ['mapping.txt','usage.txt','resources.txt']:
    f=build/'mapping/fullRelease'/report
    if f.exists():
        print('AUDIT REPORT',report,f.stat().st_size)
print('AUDIT OBFUSCATED',sum(n!=o for n,o in mapping.items()))
