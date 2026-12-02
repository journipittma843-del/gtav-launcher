import zipfile, struct, sys
extra=int(sys.argv[1]); out=sys.argv[2]
src='/root/apkwork/build/signed6x2.apk'
icons={}
for d in ('mdpi','hdpi','xhdpi','xxhdpi','xxxhdpi'):
    icons['res/mipmap-%s-v4/ic_launcher.png'%d]='res_ic_launcher_%s.png'%d
    icons['res/mipmap-%s-v4/ic_launcher_foreground.png'%d]='res_ic_launcher_foreground_%s.png'%d
zin=zipfile.ZipFile(src)
with zipfile.ZipFile(out,'w') as zo:
    for it in zin.infolist():
        name=it.filename
        if name=='classes.dex':
            continue
        elif name=='lib/arm64-v8a/libGameScopeV2.so':
            data=open('/tmp/orig2/libGameScopeV2.so','rb').read()
        elif name=='lib/arm64-v8a/libgtav_fg.so':
            data=open('/tmp/orig2/libgtav_fg.so','rb').read()
        elif name=='classes3.dex':
            data=open('/root/apkwork/c3_nohud.dex','rb').read()
        elif name=='classes10.dex':
            data=open('/root/apkwork/c10_noupdate.dex','rb').read()
        else:
            data=zin.read(name)
        if name in icons: data=open(icons[name],'rb').read()
        if name=='AndroidManifest.xml':
            data=open('/root/apkwork/launcher2/manifest_261.bin','rb').read()
        zi=zipfile.ZipInfo(name,date_time=it.date_time); zi.compress_type=it.compress_type
        if name.startswith('classes') and name.endswith('.dex'):
            n=int(name[7:-4]); zi.filename='classes%d.dex'%(n+1)
        if name=='resources.arsc':
            zi.compress_type=zipfile.ZIP_STORED
            if extra>=4:
                p=extra-4; zi.extra=struct.pack('<HH',0xD935,p)+b'\x00'*p
        zo.writestr(zi,data)
    zo.writestr('classes.dex', open('/root/apkwork/launcher2/dex/classes.dex','rb').read())
    for n in ('libvulk_loader.so','libwin_fg.so','VkLayer_win_framegen.json','liblsfg-vk-layer.so','VkLayer_LS_frame_generation.json'):
        zi=zipfile.ZipInfo('assets/vk/'+n,date_time=(2026,12,2,6,31,0)); zi.compress_type=zipfile.ZIP_DEFLATED
        zo.writestr(zi, open('/root/apkwork/launcher2/assets/vk/'+n,'rb').read())
    zo.writestr('classes2.dex', open('/root/apkwork/launcher2/strip/stripped10.dex','rb').read())
    zi=zipfile.ZipInfo('assets/donate.png',date_time=(2026,12,1,10,58,0)); zi.compress_type=zipfile.ZIP_DEFLATED
    zo.writestr(zi, open('/root/apkwork/launcher2/assets/donate.png','rb').read())
