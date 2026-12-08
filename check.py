import struct,zipfile,sys,pathlib,functools
class C:
 def __init__(self,b):
  p=8
  def u(n=2):
   nonlocal p
   x=int.from_bytes(b[p:p+n],'big');p+=n;return x
  self.cp=[None]; n=u()
  while len(self.cp)<n:
   t=u(1)
   if t==1:
    l=u(); x=b[p:p+l].decode('utf8','replace');p+=l
   elif t in (7,8,16,19,20): x=u()
   elif t in (9,10,11,12,17,18): x=(u(),u())
   elif t==15: x=(u(1),u())
   elif t in (3,4,5,6): x=u(8 if t in (5,6) else 4)
   else: raise ValueError(t)
   self.cp.append((t,x))
   if t in (5,6): self.cp.append(None)
  self.access=u(); self.name=self.cls(u()); sup=u(); self.parents=[self.cls(sup)] if sup else []
  self.parents += [self.cls(u()) for _ in range(u())]
  self.members={}
  for kind in (9,10):
   for _ in range(u()):
    flags=u(); name=self.utf(u()); desc=self.utf(u()); self.members[kind,name,desc]=flags
    for _ in range(u()): u(); l=u(4);p+=l
 def utf(self,i): return self.cp[i][1]
 def cls(self,i): return self.utf(self.cp[i][1])
 def refs(self):
  for e in self.cp:
   if e and e[0] in (9,10,11):
    a,b=e[1]; n,d=self.cp[b][1];yield e[0],self.cls(a),self.utf(n),self.utf(d)
root=pathlib.Path(sys.argv[1]); jars=[zipfile.ZipFile(p) for d in ('versions','libraries') for p in (root/d).rglob('*.jar')]; index={n:z for z in jars for n in z.namelist() if n.endswith('.class')}; local={}
for p in pathlib.Path(sys.argv[2]).rglob('*.class'):
 c=C(p.read_bytes());local[c.name]=c
@functools.lru_cache(None)
def get(n):
 if n in local:return local[n]
 z=index.get(n+'.class');return C(z.read(n+'.class')) if z else None
@functools.lru_cache(None)
def resolve(n,k,m,d):
 c=get(n)
 if not c:return (n=='java/lang/Enum' and (m,d)==('name','()Ljava/lang/String;')) or n=='java/lang/Object' and (m,d) in [('equals','(Ljava/lang/Object;)Z'),('toString','()Ljava/lang/String;'),('hashCode','()I')]
 return (k,m,d) in c.members or (m!='<init>' and any(resolve(p,k,m,d) for p in c.parents))
errors=[];count=0
for c in local.values():
 for k,n,m,d in c.refs():
  if n.startswith(('java/','javax/','[')):continue
  count+=1
  target=get(n)
  if not target or (k==11 and not target.access&512) or (k==10 and target.access&512) or not resolve(n,9 if k==9 else 10,m,d):errors.append((k,n,m,d))
print(root, count,'references checked;',len(errors),'unresolved',errors)
if errors:sys.exit(1)
