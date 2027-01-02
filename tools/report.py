"""Build an offline Chinese changelog with no third-party assets or scripts."""
import html
import re
from pathlib import Path

root = Path(__file__).resolve().parents[1]
report = (root / "CHANGELOG.md").read_text(encoding="utf-8")
target = root / "build/TinyWorkshop-report.html"

def inline(s):
    t = html.escape(s)
    t = re.sub(r'\*\*([^*]+)\*\*', r'<b>\1</b>', t)
    return re.sub(r'\x60([^\x60]+)\x60', r'<code>\1</code>', t)

def section(content):
    out = []
    table = numbered = False
    for line in content.strip().splitlines()+['']:
        if not line.startswith('|') and table:
            out.append('</tbody></table></div>')
            table = False
        if not re.match(r'^\d+\. ', line) and numbered:
            out.append('</ol>')
            numbered = False
        if not line or line.startswith('# '):
            continue
        if line.startswith('|'):
            if re.match(r'^\|[- |]+\|$', line):
                continue
            fields = [inline(x.strip()) for x in line.strip('|').split('|')]
            if not table:
                out.append('<div class="scroll"><table><thead><tr>' + ''.join('<th>'+c+'</th>' for c in fields) + '</tr></thead><tbody>')
                table = len(fields)
            else:
                assert len(fields)==table, line
                out.append('<tr>'+''.join('<td>'+c+'</td>' for c in fields)+'</tr>')
        elif line.startswith('### '):
            out.append('<h3>'+inline(line[4:])+'</h3>')
        elif re.match(r'^\d+\. ',line):
            if not numbered:
                out.append('<ol>')
                numbered=True
            out.append('<li>'+inline(line.split('. ',1)[1])+'</li>')
        elif line.startswith('- '):
            out.append('<p class="bullet">'+inline(line[2:])+'</p>')
        else:
            out.append('<p>'+inline(line)+'</p>')
    return '\n'.join(out)

overview,*chapters = report.split('\n## ')
menu = ['<a href="#summary">版本总览</a>']
body = ['<section id="summary">'+section(overview)+'</section>']
for entry in chapters:
    title,detail = entry.split('\n',1)
    version=title.split(' ')[0]
    key = 'v'+version.replace('.','-') if version[0].isdigit() else 'guidelines'
    menu.append(f'<a href="#{key}">{version if key!="guidelines" else "发布规范"}</a>')
    body.append(f'<section id="{key}"><h2>{inline(title)}</h2>'+section(detail)+'</section>')

template = """<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>轻工坊 · 版本报告</title>
<style>
:root{--dark:#142e30;--accent:#09644f;--line:#cbdcd6;--mute:#506965;--paper:#fffefa}
*{box-sizing:border-box}body{margin:0;color:#1b3734;font:16px/1.8 "Microsoft YaHei UI","PingFang SC",sans-serif;background:#f3f5ef}
header{background:var(--dark);color:white;border-top:6px solid #8ee5b7}header div,nav div,main{max-width:1060px;margin:0 auto;padding:0 26px}
header div{padding-top:32px;padding-bottom:29px}small{font:600 13px Consolas,monospace;color:#9de4be;letter-spacing:.09em}
h1{margin:6px 0 0;font-size:clamp(28px,4vw,42px);letter-spacing:.01em;line-height:1.4}header p{margin:7px 0 0;color:#c0d4ce;font-size:14px}
nav{position:sticky;top:0;z-index:2;background:var(--paper);border-bottom:1px solid var(--line)}
nav div{display:flex;gap:7px;align-items:center;overflow-x:auto;padding-top:11px;padding-bottom:11px}
nav a{white-space:nowrap;text-decoration:none;color:var(--accent);background:#e9f3ee;padding:5px 14px;font-size:14px;border-radius:5px;font-weight:600}
nav a:hover,nav a:focus{color:white;background:var(--accent)}
main{margin-bottom:48px}section{margin-top:22px;padding:25px 30px;background:var(--paper);border:1px solid var(--line);border-radius:10px;scroll-margin-top:80px}
h2{color:var(--dark);font-size:25px;line-height:1.5;margin:0 0 12px;font-weight:760}h3{border-left:5px solid #419c7b;padding-left:12px;line-height:1.45;font-size:19px;margin:32px 0 12px}
p{margin:12px 0}p:first-child{margin-top:0}p:last-child{margin-bottom:0}
li{margin-bottom:8px;padding-left:4px}li::marker,b{color:var(--accent);font-weight:bold}ol{padding-left:25px}
code{white-space:nowrap;color:#744419;font:14px Consolas,monospace;background:#f5eee4;border-radius:3px;padding:1px 4px}
.bullet{margin:6px 0 6px 12px}.bullet:before{content:'•';padding-right:9px;color:var(--accent)}
.scroll{margin:14px 0;overflow-x:auto;border:1px solid var(--line);border-radius:7px}
table{width:100%;border-collapse:collapse;line-height:1.65;font-size:15px}
td,th{padding:12px 13px;vertical-align:top;text-align:left;border-bottom:1px solid var(--line);min-width:100px;overflow-wrap:anywhere}
th{background:#e5f0ea;color:#26584a;font-weight:700}td:first-child{font-weight:600;color:var(--accent);min-width:115px}tr:last-child td{border-bottom:none}tbody tr:nth-child(even){background:#f8faf7}
@media(max-width:650px){body{font-size:15px}nav div,main,header div{padding-left:12px;padding-right:12px}header div{padding-top:20px;padding-bottom:18px}section{padding:17px 13px;margin-top:13px}h2{font-size:21px}h3{font-size:17px}nav a{padding:5px 11px;font-size:13px}td,th{padding:9px;font-size:14px;min-width:110px}table{min-width:535px}td:first-child{min-width:90px}.scroll{margin-right:-5px}header p{font-size:13px}}
@media print{body{background:white;color:black;font-size:11pt}header,section{background:white;color:black;border:none}nav,header p,small{display:none}section{padding:0;margin:12pt 0}h2,h3{break-after:avoid}td,th{font-size:9pt;padding:5pt;min-width:0}tr{break-inside:avoid}.scroll{overflow:visible}code{white-space:normal}main{padding:0}}
</style><header><div><small>TINYWORKSHOP　/　0.1.0 — 1.0.0</small>
<h1>轻工坊 · 版本报告</h1><p>7 个版本　·　物品与配方　·　现场操作　·　升级和测试记录</p></div></header>
<nav><div>__MENU__</div></nav><main>__BODY__</main></html>"""
target.parent.mkdir(exist_ok=True)
target.write_text(template.replace('__MENU__',''.join(menu)).replace('__BODY__',''.join(body)),encoding='utf-8',newline='\n')
print(len(chapters)-1,'versions ->',target.name)
