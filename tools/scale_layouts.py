#!/usr/bin/env python3
"""Sinh bản phóng to của layout widget (x1.2, x1.4, x1.6) để widget to dần theo kích thước (máy tính bảng).
Chạy lại mỗi khi sửa layout gốc: python3 tools/scale_layouts.py"""
import re, os, glob
D = os.path.join(os.path.dirname(__file__), '..', 'app/src/main/res/layout')
STEPS = {'s120': 1.2, 's140': 1.4, 's160': 1.6}
SKIP = {'widget_cd.xml'}
num = re.compile(r'"(-?\d+(?:\.\d+)?)(dp|sp)"')
def fmt(v):
    v = round(v, 1)
    return str(int(v)) if v == int(v) else str(v)
for f in sorted(glob.glob(os.path.join(D, 'widget_*.xml'))):
    b = os.path.basename(f)
    if b in SKIP or re.search(r'_s1\d0\.xml$', b): continue
    src = open(f, encoding='utf-8').read()
    for tag, k in STEPS.items():
        out = num.sub(lambda m: '"%s%s"' % (fmt(float(m.group(1)) * k), m.group(2)), src)
        open(os.path.join(D, b[:-4] + '_' + tag + '.xml'), 'w', encoding='utf-8').write(out)
        print('->', b[:-4] + '_' + tag + '.xml')
