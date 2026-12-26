"""Real holder, cached Kotlin/coroutines; no Android/network/account writes."""
from pathlib import Path
import hashlib,json,os,shutil,subprocess
HERE=Path(__file__).resolve().parent
MODULE=HERE.parents[2]
SOURCE=MODULE/'src/main/java/vn/hutech/foodexpress/driver/ui/profile/DriverAvatarStateHolder.kt'
OUT=MODULE/'build/profile-avatar-checks'
def main():
 OUT.mkdir(parents=True,exist_ok=True)
 cache=Path(os.environ.get('GRADLE_USER_HOME',Path.home()/'.gradle'))/'caches/modules-2/files-2.1'
 def jar(g,n,v):return str(next(p for p in (cache/g/n/v).rglob('*.jar') if not p.name.endswith(('-sources.jar','-javadoc.jar'))))
 def kt(n):return jar('org.jetbrains.kotlin',n,'2.2.21')
 runtime=[kt('kotlin-stdlib'),jar('org.jetbrains.kotlinx','kotlinx-coroutines-core-jvm','1.10.2')]
 compiler=[kt(n) for n in ['kotlin-compiler-embeddable','kotlin-stdlib','kotlin-script-runtime','kotlin-daemon-embeddable']]+[jar('org.jetbrains.kotlin','kotlin-reflect','1.6.10'),runtime[1],jar('org.jetbrains','annotations','23.0.0')]
 java=str(Path(os.environ['JAVA_HOME'])/'bin/java.exe') if os.environ.get('JAVA_HOME') else shutil.which('java')
 classes=OUT/'classes';classes.mkdir(exist_ok=True)
 built=subprocess.run([java,'-cp',os.pathsep.join(compiler),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','17','-classpath',os.pathsep.join(runtime),'-d',str(classes),str(SOURCE),str(HERE/'DriverAvatarStateChecks.kt')],capture_output=True,encoding='utf8',errors='replace')
 (OUT/'compile.log').write_text(built.stdout+built.stderr,encoding='utf8')
 if built.returncode:print(built.stdout+built.stderr);return built.returncode
 run=subprocess.run([java,'-cp',os.pathsep.join([str(classes)]+runtime),'DriverAvatarStateChecksKt'],capture_output=True,encoding='utf8',errors='replace',timeout=45)
 (OUT/'results.log').write_text(run.stdout+run.stderr,encoding='utf8')
 (OUT/'SOURCE_SHA.json').write_text(json.dumps({str(p):hashlib.sha256(p.read_bytes()).hexdigest() for p in [SOURCE,HERE/'DriverAvatarStateChecks.kt']},indent=2),encoding='utf8')
 print(run.stdout+run.stderr);return run.returncode
if __name__=='__main__':raise SystemExit(main())
