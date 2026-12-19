import re,subprocess,os,shutil
os.chdir(os.path.expanduser('~/jw'))
p='com/example/licensedialog/devil.java'
s=open(p).read()
u=input('Naya Firebase URL: ').strip().rstrip('/')
if not re.match(r'^https://[^/\s]+\.(firebaseio\.com|firebasedatabase\.app)$',u):
    print('URL galat hai'); raise SystemExit
K=[int(x,0) for x in re.search(r'int\[\] K = \{([^}]*)\}',s).group(1).split(',')]
arr=','.join(str(ord(c)^K[i%len(K)]) for i,c in enumerate(u))
s=re.sub(r'int\[\] D = \{[^}]*\};','int[] D = {'+arr+'};',s)
open(p,'w').write(s)
shutil.rmtree('out',ignore_errors=True); os.makedirs('out')
a=os.path.expanduser('~/android.jar')
if subprocess.call(['ecj','-cp',a,'-d','out',p])!=0:
    print('Compile fail'); raise SystemExit
if subprocess.call(['dx','--dex','--output=classes.dex','out'])!=0:
    print('dx fail'); raise SystemExit
shutil.copy('classes.dex','/sdcard/Download/classes.dex')
print('Ho gaya: /sdcard/Download/classes.dex  ->  URL:',u)
