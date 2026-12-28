#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
把 assets/ 目录打成离线数据包。

用法：
    python3 pack_data_zip.py <assets目录> <输出zip路径>

规则：图片/字体/音视频用 STORED（不压缩，读取快），HTML/JSON 用 DEFLATED（省体积）。
产出约 1.27GB、10240 个文件，耗时 30~60 秒。
"""
import os
import sys
import time
import zipfile

STORE = {'.png', '.jpg', '.jpeg', '.webp', '.gif',
         '.woff', '.woff2', '.ttf', '.otf',
         '.mp3', '.ogg', '.mp4', '.webm'}


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        sys.exit(1)
    root, out = sys.argv[1], sys.argv[2]
    t0 = time.time()
    stored = deflated = 0
    with zipfile.ZipFile(out, 'w', allowZip64=True) as z:
        for dp, dn, fn in os.walk(root):
            for f in fn:
                fp = os.path.join(dp, f)
                rel = os.path.relpath(fp, root)
                ext = os.path.splitext(f)[1].lower()
                zi = zipfile.ZipInfo.from_file(fp, rel)
                zi.compress_type = zipfile.ZIP_STORED if ext in STORE else zipfile.ZIP_DEFLATED
                if zi.compress_type == zipfile.ZIP_DEFLATED:
                    deflated += 1
                else:
                    stored += 1
                with open(fp, 'rb') as fh, z.open(zi, 'w') as w:
                    w.write(fh.read())
    print('stored=%d deflated=%d size=%d bytes (%.2f GB) %.1fs' % (
        stored, deflated, os.path.getsize(out), os.path.getsize(out) / 1073741824, time.time() - t0))


if __name__ == '__main__':
    main()
