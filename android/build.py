from pathlib import Path
from subprocess import run
import sys,os,zipfile
os.chdir(Path(__file__).parent)
sdk=Path(os.environ['ANDROID_SDK_ROOT'])
tools=sdk/'build-tools/35.0.0'
android=sdk/'platforms/android-35/android.jar'
jdk=Path(os.environ['BUILD_JDK'])/'bin'
def call(*args):run([str(v) for v in args],check=True)

out=Path('native-out');out.mkdir(exist_ok=True)
import tempfile
workspace=tempfile.TemporaryDirectory(dir=out)
classes=Path(workspace.name)
classes.mkdir(exist_ok=True)
java=jdk/'java.exe'
call(jdk/'javac.exe','-encoding','UTF-8','--release','8','-classpath',android,'-d',classes,'Main.java','Room.java')
call(java,'-Xmx384m','-cp',tools/'lib/d8.jar','com.android.tools.r8.D8','--min-api','26','--lib',android,'--output',out,*classes.rglob('*.class'))
call(tools/'aapt.exe','package','-f','-M','AndroidManifest.xml','-I',android,'-S','res','-A','assets','-F','native-out/raw.apk')
with zipfile.ZipFile('native-out/raw.apk','a') as z:z.write('native-out/classes.dex','classes.dex',zipfile.ZIP_DEFLATED)
call(tools/'zipalign.exe','-f','4','native-out/raw.apk','native-out/aligned.apk')
key=Path('local-debug.jks')
if not key.exists():call(jdk/'keytool.exe','-genkeypair','-storetype','JKS','-keystore',key,'-storepass','android','-keypass','android','-alias','androiddebugkey','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=Android Debug,O=Android,C=US')
apk='../WhoIsTheLord.apk'
sign=[java,'-jar',tools/'lib/apksigner.jar']
call(*sign,'sign','--ks',key,'--ks-pass','pass:android','--out',apk,'native-out/aligned.apk')
call(*sign,'verify','--verbose',apk)
print(Path(apk).stat().st_size,'bytes')
