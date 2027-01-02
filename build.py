"""TinyWorkshop: Python 3.10+ and JDK 25. Build/test only. No server starts here."""
from __future__ import annotations
import argparse,hashlib,json,os,re,shutil,subprocess,tempfile,urllib.request,zipfile
from pathlib import Path
BASE=Path(__file__).resolve().parent
BUILD=BASE/'build'
PAPER_SHA='4f241ca112ac83c862ef6ccb06fa9b6f89a2e65a3ca20d0d3e0ab90815683a80'
MC_SHA='d052f14d7a173734fba553711e5b570162e2f2a313267ee31a21b975a679be64'
API='paper-api-26.3.build.278-stable.jar'
TEST_LIBS=[
('org.mockbukkit.mockbukkit','mockbukkit-v26.3','4.134.1','f614a797c5e7c3e31a0a98e9eb394db71d0316b6bfa8babd0bd45dadef2b8ccf'),
('org.jetbrains','annotations','26.1.0','ebc7aec252ed0c7d2d04c039d7f00e69f7b86b1f493c741d67b3ef31b986b054'),
('org.hamcrest','hamcrest','3.0','5d66b6a4a680755cb6ed7cb104fa7835ef644667586ff0737adeb977c39ecdbc'),
('net.bytebuddy','byte-buddy','1.18.11','e32f454c2c1f4aca982f9ec764ed892d9a6eee7e8a77f435cbdd180f6ffdb821'),
('org.junit.platform','junit-platform-console-standalone','6.1.3','e62b96ac475dbcde8599ea905d088f65d90778f86e259b856a49fa5c4ea256ec'),
('org.apache.maven.resolver','maven-resolver-connector-basic','1.9.18','f88d97d0f18571a675e73b45d6a9384b00322c9fae514ad6761d65b729a4e82a'),
('org.apache.maven.resolver','maven-resolver-transport-http','1.9.18','1fa02272da7a604718f22e2bc9775f14350487548ffc30a2ffaaE1C2D1D1A58A'.lower())]
def checked(file,expect):
    if hashlib.sha256(file.read_bytes()).hexdigest()!=expect:raise SystemExit('SHA-256 mismatch '+str(file))
    return file
def dependency(folder,url,expected,offline):
    folder.mkdir(parents=True,exist_ok=True)
    file=folder/url.split('/')[-1]
    if not file.exists():
        if offline:raise SystemExit('Missing dependency '+str(file))
        print('Downloading',file.name,flush=True)
        req=urllib.request.Request(url,headers={'User-Agent':'Codex-WorkshopDev/0.1 (https://openai.com/codex/)'})
        with urllib.request.urlopen(req,timeout=150) as r:payload=r.read()
        if hashlib.sha256(payload).hexdigest()!=expected:raise SystemExit('SHA-256 mismatch for '+file.name)
        file.write_bytes(payload)
    return checked(file,expected)
def read_libraries(file,folder):
    with zipfile.ZipFile(file) as z:
        for path in z.namelist():
            if path.startswith('META-INF/libraries/') and path.endswith('.jar'):
                target=folder/path.split('/')[-1]
                if not target.is_file():target.write_bytes(z.read(path))
def binary(name):
    root=os.environ.get('JAVA_HOME')
    result=shutil.which(name,path=str(Path(root)/'bin') if root else None)
    if not result:raise SystemExit('Install JDK 25, missing '+name)
    return result
def check_rules():
    """Keep the gameplay layer usable in a plain Java project, without Paper on the classpath."""
    with tempfile.TemporaryDirectory(dir=BUILD,prefix='rules-') as tmp:
        package=Path('java/cn/craftwork/rules')
        files=sorted(str(p) for p in (BASE/'src/main'/package).rglob('*.java'))
        files.append(str(BASE/'src/test'/package/'RulesCheck.java'))
        subprocess.run([binary('javac'),'-encoding','UTF-8','-proc:none','--release','25',
                        '-cp',tmp,'-d',tmp,*files],check=True)
        subprocess.run([binary('java'),'-cp',tmp,'cn.craftwork.rules.RulesCheck'],check=True)
def run():
    parser=argparse.ArgumentParser()
    mode=parser.add_mutually_exclusive_group()
    mode.add_argument('--test',action='store_true',help='Run isolated rule checks plus the plugin tests')
    mode.add_argument('--rules',action='store_true',help='Run JDK-only rule checks without downloads')
    parser.add_argument('--offline',action='store_true')
    parser.add_argument('--paper',type=Path)
    parser.add_argument('--vanilla',type=Path)
    parser.add_argument('--test-libs',type=Path,default=BUILD/'test-deps')
    a=parser.parse_args()
    cache=BUILD/'cache'
    BUILD.mkdir(exist_ok=True)
    if a.rules or a.test:check_rules()
    if a.rules:return
    paper=checked(a.paper,PAPER_SHA) if a.paper else dependency(cache,'https://fill-data.papermc.io/v1/objects/'+PAPER_SHA+'/paper-26.3-278.jar',PAPER_SHA,a.offline)
    with zipfile.ZipFile(paper) as z:
        checksum,mojang,_=z.read('META-INF/download-context').decode().strip().split('\t')
        if checksum!=MC_SHA or not mojang.startswith('https://piston-data.mojang.com/'):raise SystemExit('Unexpected upstream')
    vanilla=checked(a.vanilla,MC_SHA) if a.vanilla else dependency(cache,mojang,MC_SHA,a.offline)
    javac=binary('javac')
    java=binary('java')
    with tempfile.TemporaryDirectory(dir=BUILD,prefix='stage-') as tmp:
        stage=Path(tmp);libs=stage/'api';libs.mkdir()
        read_libraries(paper,libs);read_libraries(vanilla,libs)
        if not (libs/API).exists():raise SystemExit('Paper 26.3 API not found')
        def compile_to(kind,cp,folder=BASE):
            dst=stage/((folder.name if folder!=BASE else 'core')+'-'+kind)
            dst.mkdir()
            src=folder/'src'/kind
            files=sorted(str(p) for p in (src/'java').rglob('*.java'))
            if not files:raise SystemExit('No Java source under '+str(folder))
            subprocess.run([javac,'-J-Duser.language=en','-encoding','UTF-8','-proc:none','--release','25','-cp',cp,'-d',str(dst),*files],check=True)
            if (src/'resources').exists():shutil.copytree(src/'resources',dst,dirs_exist_ok=True)
            return dst
        def plugin(folder,cp):
            classes=compile_to('main',cp,folder)
            manifest=(classes/'plugin.yml').read_text('utf-8')
            name=re.search(r'(?m)^name: ([A-Za-z0-9]+)$',manifest)[1]
            version=re.search(r"(?m)^version: '([0-9]+\.[0-9]+\.[0-9]+)'",manifest)[1]
            jar=stage/(name+'-'+version+'.jar')
            with zipfile.ZipFile(jar,'w') as archive:
                for path in sorted(classes.rglob('*')):
                    if path.is_file():
                        info=zipfile.ZipInfo(path.relative_to(classes).as_posix(),(2027,1,1,0,0,0))
                        info.compress_type=zipfile.ZIP_DEFLATED
                        archive.writestr(info,path.read_bytes())
            return jar
        api=str(libs/'*')
        core=plugin(BASE,api)
        # Compile each leaf in isolation. No sibling jar or shared source tree on its classpath.
        jars=[core]
        for folder in sorted((BASE/'modules').iterdir()):
            if (folder/'src/main/resources/plugin.yml').is_file():
                jars.append(plugin(folder,os.pathsep.join([str(core),api])))
        if any(jar.stem.rsplit('-',1)[-1]!=core.stem.rsplit('-',1)[-1] for jar in jars):
            raise SystemExit("Module versions must match the core")
        if a.test:
            testlibs=stage/'testlib';testlibs.mkdir()
            for group,name,v,sha in TEST_LIBS:
                url='https://repo.maven.apache.org/maven2/'+group.replace('.','/')+'/'+name+'/'+v+'/'+name+'-'+v+'.jar'
                file=dependency(a.test_libs,url,sha,a.offline)
                shutil.copyfile(file,testlibs/file.name)
            cp=os.pathsep.join(map(str,[*jars,libs/'*',testlibs/'*']))
            tests=compile_to('test',cp)
            args=[java,'-Dfile.encoding=UTF-8','-Djava.awt.headless=true','-Dstdout.encoding=UTF-8','-Dstderr.encoding=UTF-8','-Dtinyworkshop.preview='+str(stage/'panels.json'),'-Dtinyworkshop.jars='+str(stage),'-cp',cp+os.pathsep+str(tests),
             'org.junit.platform.console.ConsoleLauncher','execute','--disable-ansi-colors','--details=tree','--fail-if-no-tests','--select-class=cn.craftwork.OfflineTest']
            res=subprocess.run(args,cwd=stage,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
            output=res.stdout.decode('utf-8','replace').replace('\r\n','\n')
            print(output,flush=True)
            (BUILD/'test-results.txt').write_text(output,encoding='utf-8')
            if res.returncode or not re.search(r'\[\s*[1-9]\d* tests successful',output) or re.search(r'\[\s*[1-9]\d* tests (?:skipped|aborted|failed)',output):
                raise SystemExit('Offline tests did not all pass')
            shutil.copyfile(stage/'panels.json',BUILD/'panels.json')
        plugins=BUILD/'plugins'
        plugins.mkdir(exist_ok=True)
        # Never ship duplicate plugin versions after rebuilding across a release.
        # Only archive generated names for the six modules in this successful build.
        for jar in jars:
            stem=jar.stem.rsplit('-',1)[0]
            for old in plugins.glob(stem+'-*.jar'):
                if old.name==jar.name or old.is_symlink() or not old.is_file():continue
                if not re.fullmatch(re.escape(stem)+r'-\d+\.\d+\.\d+\.jar',old.name):continue
                archive=BUILD/'previous'/hashlib.sha256(old.read_bytes()).hexdigest()
                archive.mkdir(parents=True,exist_ok=True)
                target=archive/old.name
                if target.exists() and target.read_bytes()!=old.read_bytes():
                    raise SystemExit("Archive mismatch: "+str(target))
                old.replace(target)
        with zipfile.ZipFile(BUILD/('TinyWorkshop-'+core.stem.split('-')[-1]+'-plugins.zip'),'w') as bundle:
            for jar in jars:
                shutil.copyfile(jar,plugins/jar.name)
                info=zipfile.ZipInfo(jar.name,(2027,1,1,0,0,0))
                bundle.writestr(info,jar.read_bytes())
                print(jar.name,hashlib.sha256(jar.read_bytes()).hexdigest())
if __name__=='__main__':run()
