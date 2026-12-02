import zipfile,struct,sys
p=sys.argv[1]; z=zipfile.ZipFile(p); i=z.getinfo('resources.arsc')
with open(p,'rb') as f: f.seek(i.header_offset); h=f.read(30)
nl,el=struct.unpack('<HH',h[26:30]); d=i.header_offset+30+nl+el
print(d%4)
