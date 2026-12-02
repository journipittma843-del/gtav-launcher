import struct, sys

def parse_pool(b, off):
    typ, hs, size = struct.unpack('<HHI', b[off:off+8])
    assert typ == 0x0001, hex(typ)
    cnt, scnt, flags, sstart, sstyle = struct.unpack('<IIIII', b[off+8:off+28])
    strings = []
    data_base = off + sstart
    for i in range(cnt):
        so, = struct.unpack('<I', b[off+hs+4*i:off+hs+4*i+4])
        p = data_base + so
        if flags & 0x100:  # UTF-8
            l = b[p]; p += 1
            if l & 0x80: p += 1
            l2 = b[p]; p += 1
            if l2 & 0x80: l2 = ((l2 & 0x7f) << 8) | b[p]; p += 1
            strings.append(('u8', b[p:p+l2].decode('utf-8', 'replace')))
        else:
            l, = struct.unpack('<H', b[p:p+2]); p += 2
            if l & 0x8000:
                l2, = struct.unpack('<H', b[p:p+2]); p += 2
                l = ((l & 0x7fff) << 16) | l2
            strings.append(('u16', b[p:p+2*l].decode('utf-16-le', 'replace')))
    return dict(off=off, hs=hs, size=size, cnt=cnt, scnt=scnt, flags=flags, sstart=sstart, sstyle=sstyle, strings=strings)

def build_pool(pool, new_strings):
    enc = pool['strings'][0][0] if pool['strings'] else 'u16'
    data = bytearray(); offsets = []
    for s in new_strings:
        offsets.append(len(data))
        if enc == 'u16':
            raw = s.encode('utf-16-le'); n = len(raw)//2
            if n > 0x7fff:
                data += struct.pack('<H', 0x8000 | (n >> 16)) + struct.pack('<H', n & 0xffff)
            else:
                data += struct.pack('<H', n)
            data += raw + b'\x00\x00'
        else:
            raw = s.encode('utf-8')
            if len(raw) > 0x7f:
                data += bytes([0x80 | (len(raw) >> 8), len(raw) & 0xff])
            else:
                data += bytes([len(raw)])
            data += raw + b'\x00'
        while len(data) % 4: data += b'\x00'
    hs = 28
    cnt = len(new_strings); scnt = pool['scnt']
    sstart = hs + 4*cnt + 4*scnt
    size = sstart + len(data)
    out = bytearray()
    out += struct.pack('<HHI', 0x0001, hs, size)
    out += struct.pack('<IIIII', cnt, scnt, pool['flags'] & ~0x1, sstart, 0)
    for o in offsets: out += struct.pack('<I', o)
    out += b'\x00' * (4*scnt)
    out += data
    return bytes(out)

def patch(b, repl):
    pool = parse_pool(b, 8)
    strs = [s for _, s in pool['strings']]
    changed = False
    for i, s in enumerate(strs):
        if s in repl:
            strs[i] = repl[s]; changed = True
    if not changed: raise SystemExit('no target string found')
    newpool = build_pool(pool, strs)
    delta = len(newpool) - pool['size']
    rest = b[8+pool['size']:]
    hdr = bytearray(b[:8])
    total = struct.unpack('<I', hdr[4:8])[0] + delta
    hdr[4:8] = struct.pack('<I', total)
    return bytes(hdr) + newpool + rest

if __name__ == '__main__':
    import json
    src, dst = sys.argv[1], sys.argv[2]
    repl = json.loads(sys.argv[3])
    open(dst, 'wb').write(patch(open(src, 'rb').read(), repl))
