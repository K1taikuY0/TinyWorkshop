"""Build the handoff manifest from the actual tested menus and the stable gameplay item IDs."""
import csv
import json
import re
from pathlib import Path
from collections import defaultdict

root = Path(__file__).resolve().parents[1]
out = root / 'build/art'
out.mkdir(exist_ok=True,parents=True)
pages=json.loads((root/'build/panels.json').read_text(encoding='utf-8'))
rows={}
def add(key,title,material,group,priority='2',source='物品'):
    assert key not in rows and re.fullmatch('[a-z0-9_]+',key),key
    model='tinyworkshop:'+group+'/'+key.removeprefix('menu_')
    rows[key]={'id':key,'title':title,'model':model,'material':material,'priority':priority,'source':source}
items=[
    ('sigil','微光印记','AMETHYST_SHARD'),('compass','工坊指南针','COMPASS'),('farmer','小麦小人','BARREL'),('miner','铁矿小人','BARREL'),
    ('hammer','蒸汽锤','BARREL'),('assembler','装配机','BARREL'),('stall','小摊','BARREL'),
    ('lamp','铜矿灯','LANTERN'),('shaft','机械主轴','IRON_BARS'),('wand','微光杖','BLAZE_ROD'),
    ('magnet','磁铁矿','FLINT'),('crown','瓜王冠','CARVED_PUMPKIN'),('ember','炉心火种','BLAZE_POWDER'),
    ('shell','回声螺','NAUTILUS_SHELL'),('plume','林风羽','FEATHER'),('depot','补给柜','BARREL')]
for item in items:add(*item,'items','1')
extra=[]
for key,screen in pages.items():
    if key.startswith('make_helper_'):
        extra.append((key.removeprefix('make_'),screen['heading'],'BARREL'))
assert len(extra)==58
for item in extra:add(*item,'items','2')
items.extend(extra)
add('seed_wheat','改良小麦种子','WHEAT_SEEDS','seeds')
for kind in ['honey','glow','tide','leaf','buoy','firefly']:
    page=pages['cross_'+kind]['slots']
    label=page['23']['label']
    add('seed_'+kind,label,'WHEAT_SEEDS','seeds')
    add('crop_'+kind,label.removesuffix('种子'),'DRIED_KELP' if kind in ('tide','leaf','firefly') else 'WHEAT','crops')
    add('meal_'+kind,page['25']['label'],'BREAD','meals')
for kind,title in [('coast','海岸饭团'),('ridge','山行便当'),('dusk','暮光鱼排')]:
    add('meal_'+kind,title,'BREAD','meals')
seen=defaultdict(list)
for page in pages.values():
    for c in page['slots'].values():
        seen[c['model']].append(c)
fallback={'menu_station_emerald':('小摊状态','EMERALD'),'menu_station_raw_iron':('铁矿小人状态','RAW_IRON'),
  'menu_summon_forge_boss':('熔炉守卫召唤','COAL'),'menu_summon_tide_boss':('回声潜王召唤','KELP'),
  'menu_prev':('上一页','ARROW'),'menu_next_page':('下一页','ARROW'),'menu_waiting':('玩法暂未开放','CLOCK'),
  'menu_complete':('已完成','NETHER_STAR / COMPASS'),'menu_take_crown':('取下瓜王冠','CARVED_PUMPKIN')}
for mat in ('coal','raw_iron','raw_copper','raw_gold','iron_ingot','gold_ingot','copper_ingot',
            'redstone','lapis_lazuli','diamond','emerald','wheat','slime_ball','bone_meal'):
    block={'bone_meal':'bone_block','wheat':'hay_block','slime_ball':'slime_block','lapis_lazuli':'lapis_block'}.get(
        mat,mat.removesuffix('_ingot')+'_block')
    fallback['menu_compact_'+mat]=('普通材料压块',block.upper())
for key,screen in pages.items():
    if not key.startswith('family_'):continue
    for slot,cell in screen['slots'].items():
        if '  ' in cell['label'] and int(slot)<45:
            fallback['menu_station_'+cell['icon'].lower()]=(cell['label'].split('  ')[0]+'小人状态',cell['icon'])
for kind in ['wheat','honey','glow','tide','leaf','buoy','firefly']:
    fallback['menu_seed_'+kind]=('小人换种','WHEAT_SEEDS')
labels={'menu_order_0':'粮食委托','menu_order_1':'矿物委托','menu_order_2':'收成委托',
  'menu_confirm':'确认操作','menu_cancel':'取消操作','menu_next':'下一步目标','menu_mark':'引路灯状态',
  'menu_offer':'摊位商品预览','menu_collect_one':'单个小人收货','menu_machine_status':'机器状态',
  'menu_upgrade':'升级小人','menu_parent_wheat':'田里亲本小麦','menu_rewards':'里程碑奖励',
  'menu_summon_pumpkin':'南瓜大王召唤','menu_focus_magic':'优先发展魔法','menu_focus_industry':'优先发展工业',
  'menu_select_plan':'更换装配产品','menu_style_shaft':'机械主轴制作','menu_style_sigil':'印记制作','menu_style_stick':'木棍制作','menu_refresh':'刷新页面'}
dynamic={'menu_order_0','menu_order_1','menu_order_2','menu_next','menu_offer','menu_collect_one','menu_machine_status','menu_mark'}
for key,cells in sorted(seen.items()):
    title=labels.get(key,cells[0]['label'].split(' · ')[0].split('  ')[0].removeprefix('✓ '))
    icons=' / '.join(sorted({c['icon'] for c in cells}))
    if key in dynamic:icons='随内容变化'
    add(key,title,icons,'ui','1' if key.startswith(('menu_lane_', 'menu_recipe_')) or key in ('menu_next','menu_home','menu_orders','menu_starter','menu_stations','menu_awards') else '3','面板')
for item in ('wheat','torch','bread','cooked_cod','coal','copper_ingot','iron_ingot','stick','arrow','feather','leather','bone'):
    fallback['menu_project_'+item]=('每周共建材料',item.upper())
for count in range(1,5):
    fallback['menu_deliver_'+str(count)]=('交付 '+str(count)+' 批','WHEAT')
fallback.update({
    'menu_tower_live':('守塔中','BELL'),'menu_tower_join':('加入守塔','CAMPFIRE'),
    'menu_upgrade_iron_ingot':('替代改装','IRON_INGOT'),'menu_preview_heart':('守心胸甲预览','IRON_CHESTPLATE'),
    'menu_preview_reaper':('垄作锄预览','IRON_HOE'),'menu_preview_hunter':('巡猎弓预览','BOW')})
for key,(title,icon) in fallback.items():
    if key not in rows:add(key,title,icon,'ui','3','条件面板')
assert len({it["model"] for it in rows.values()})==len(rows)
ordered=sorted(rows.values(),key=lambda x:(x['priority'],x['id']))
with (out/'models.csv').open('w',encoding='utf-8-sig',newline='') as f:
    writer=csv.writer(f)
    writer.writerow(['编号','中文参考','建议资源名','原版载体或示例','优先级','使用位置'])
    for r in ordered:writer.writerow(list(r.values()))
(out/'models.json').write_text(json.dumps(ordered,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
(out/'art.example.yml').write_text('# 等模型和客户端资源包就绪后，再取消对应行的注释。\n'+''.join(
    '# '+r["id"]+': '+r["model"]+'\n' for r in ordered),encoding='utf-8',newline='\n')
item_count=sum(r['source']=='物品' for r in ordered)
print(item_count,'item IDs,',len(rows)-item_count,'menu IDs,',sum(r["priority"]=='1' for r in ordered),'first priority')
