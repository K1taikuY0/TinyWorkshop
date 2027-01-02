// Short, original timing exercise. It never connects to a game server or awards items.
const drill=$('drill'), board=$('arena').getContext('2d'), swing=$('swing');
const lamps=[[192,49],[318,139],[192,232],[66,139]],dirs=['北','东','南','西'];
const lightButtons=dirs.map((d,i)=>{
  const button=node('button');button.append(node('span',d+'灯'));button.setAttribute('aria-label','接'+d+'灯');
  button.dataset.lamp=i;button.style.left=lamps[i][0]/384*100+'%';button.style.top=(lamps[i][1]+10)/288*100+'%';
  button.onclick=()=>reach(i);$('lamp-buttons').append(button);return button;
});
let training,frame=0;
function openWatch(hard=false){
  if(!drill.open)drill.showModal();
  cancelAnimationFrame(frame);
  training={wave:1,waves:hard?4:3,hard,light:100,side:-1,phase:'ready',at:0,motion:0,x:150,y:167,last:0};
  $('fight-title').textContent=hard?'英雄守塔演练':'守住长明灯塔';
  swing.disabled=false;swing.textContent='开始演练';swing.focus();
  showWatch();paintArena(performance.now());
}
drill.onclose=()=>{cancelAnimationFrame(frame);training=null};
$('training').onclick=()=>openWatch(false);
$('story').onclick=()=>go('journey');
$('exit-watch').onclick=()=>drill.close();
function showWatch(){
 const a=training;if(!a)return;
 $('wave-count').textContent='第 '+a.wave+' / '+a.waves+' 波';
 $('level').textContent='灯火 '+a.light;
 $('fire').style.width=a.light+'%';
 $('fire').style.background=a.light<=30?'#ff8955':'#ffcd6c';
 lightButtons.forEach((b,i)=>{b.classList.toggle('bright',a.phase==='call'&&i===a.side);b.disabled=a.phase!=='call'});
}
function signal(){
 const a=training,now=performance.now();
 a.phase='call';a.side=a.side<0?Math.floor(Math.random()*4):(a.side+1+Math.floor(Math.random()*3))%4;
 a.at=now+(a.hard?4000:6500);a.motion=0;
 swing.disabled=true;swing.textContent='先接灯';showWatch();
}
function reach(i){
 const a=training;if(!a||a.phase!=='call'||performance.now()>=a.at)return;
 if(a.side!==i){miss('方向错了');return}
 a.phase='run';a.motion=performance.now();a.sx=a.x;a.sy=a.y;a.at=a.motion+410;
 a.light=Math.min(100,a.light+(a.hard?10:14));showWatch();
}
function miss(reason){
 const a=training;
 a.light=Math.max(0,a.light-(a.hard?30:25));a.phase=a.light===0?'lost':'miss';a.fail=reason;a.at=performance.now()+1250;
 if(a.phase==='lost'){swing.disabled=false;swing.textContent='再试一次'}
 showWatch();
}
function attack(){
 const a=training;if(!a)return;
 if(['won','lost'].includes(a.phase)){openWatch(a.hard);return}
 if(a.phase==='ready'){signal();frame=requestAnimationFrame(paintArena);return}
 if(a.phase!=='break'||performance.now()>=a.at)return;
 a.phase=a.wave===a.waves?'won':'pause';a.at=performance.now()+1050;a.motion=performance.now();
 swing.disabled=a.phase!=='won';swing.textContent=a.phase==='won'?'再练一次':'准备中';showWatch();
}
swing.onclick=attack;
drill.addEventListener('keydown',e=>{
 const k=e.key.toLowerCase(),i=['arrowup','arrowright','arrowdown','arrowleft'].indexOf(k),j=['w','d','s','a'].indexOf(k);
 if(i>=0||j>=0||k===' '){e.preventDefault();if(!e.repeat){if(k===' ')attack();else reach(Math.max(i,j))}}
});
function paintArena(t){
 const a=training;if(!a||!drill.open)return;
 if(a.phase==='call'&&t>=a.at)miss('错过了灯火');
 if(a.phase==='break'&&t>=a.at)miss('反击太晚');
 if(a.phase==='pause'&&t>=a.at){a.wave++;signal()}
 if(a.phase==='miss'&&t>=a.at)signal();
 const to=lamps[a.side];
 if(a.phase==='run'){
   const f=Math.min(1,(t-a.motion)/410);
   a.x=a.sx+(to[0]+(a.side===1?-28:23)-a.sx)*f;
   a.y=a.sy+(to[1]+8-a.sy)*f-6*Math.sin(f*Math.PI);
   if(t>=a.at){a.phase='break';a.at=t+(a.hard?4000:6000);swing.disabled=false;swing.textContent='反击！'}
 }
 const clock=Math.ceil(Math.max(0,a.at-t)/1000)+' 秒';
 const label={ready:'等灯亮起，点对应方向',call:'接'+dirs[a.side]+'灯 · '+clock,run:'正在接灯…',break:(a.wave===a.waves?'骑士破甲':'接灯成功')+' · '+clock,
   pause:'守住了！准备下一波',miss:a.fail+' · 再接一次',lost:'灯火熄灭',won:'灯塔长明！已完成演练'}[a.phase];
 if($('watch-call').textContent!==label)$('watch-call').textContent=label;
 const b=board;
 function rect(x,y,w,h,c){b.fillStyle=c;b.fillRect(Math.round(x),Math.round(y),Math.round(w),Math.round(h))}
 function halo(x,y,r,c){let g=b.createRadialGradient(x,y,0,x,y,r);g.addColorStop(0,c);g.addColorStop(1,'#ffaf1500');rect(x-r,y-r,r*2,r*2,g)}
 function block(x,y,w,h,d,c1,c2,edge){rect(x-1,y-d-1,w+2,h+d+2,edge);rect(x,y,w,h,c2);rect(x,y-d,w,h,c1);rect(x+1,y-d+1,w-2,2,'#ffffff26');rect(x,y+h-2,w,2,'#00000025')}
 function bush(x,y,size,seed){
   rect(x-size/2,y,size,size*.33,'#0e2527');rect(x-size*.1,y-6,size*.2,10,'#64513e');
   for(let i=0;i<3;i++){
    const w=size*(1-i*.2),top=y-i*size*.3-5;
    block(x-w*.5,top,w,w*.31,5,['#265545','#326648','#498059'][i],['#133636','#20483f','#2c5947'][i],'#102f31');
    rect(x-w*.35+seed%4,top-4,6,2,'#80ac604d');
   }
 }
 rect(0,0,384,288,'#122d36');
 for(let z=0;z<18;z++)for(let x=0;x<24;x++){
  const n=(x*133+z*41+x*z*13)%19;let c=['#183d37','#1b4240','#1b3e39','#1c413c'][n%4];
  if(x>=2&&x<=21&&z>=1&&z<=16)c=['#295842','#25523f','#285743','#295442'][n%4];
  const walk=x>=10&&x<=13&&z>1&&z<16||z>=7&&z<=10&&x>=3&&x<=20;
  if(walk)c=['#506559','#425c54','#496359','#54695c'][n%4];
  rect(x*16,z*16,16,16,c);
  if(walk){rect(x*16,z*16,16,1,'#223f3f6e');rect(x*16,z*16,1,16,'#223f3f66')}
  rect(x*16+2+n%8,z*16+3+n%10,n%3+2,1,walk?'#73938091':'#548053');
  if(!walk&&n%4===1)rect(x*16+4,z*16+9,2,2,n===5?'#dda854':'#6e9790');
 }
 for(let i=0;i<16;i++){
   let n=(i*43)%15;let x=i*26-3;
   if(x<145||x>222)bush(x,n+5,20+n,i);
   if(x<145||x>235)bush(x,n+280,24+n,i);
 }
 for(let i=0;i<10;i++){bush((i*9)%19,i*32+5,24+i%4*4,i);bush(368+13*(i%2),i*33,23+i%4*4,i)}
 for(const x of [120,245])for(const y of [79,205]){
   block(x-11,y,22,12,8,'#72877b','#405447','#152d30');block(x-8,y-4,16,9,13,'#53695e','#354f49','#162e32');
   rect(x-9,y-17,7,4,'#73994e');rect(x-7,y-14,3,8,'#49734f');
 }
 halo(192,136,70,'#f8b34d41');
 block(170,137,44,24,9,'#cc8053','#914531','#283837');
 block(174,127,36,22,10,'#7aaf8e','#447366','#203938');
 for(const x of [174,205])rect(x,99,5,44,'#624335');
 rect(170,98,44,7,'#9b6435');rect(171,99,42,2,'#eda965');
 rect(190,103,4,10,'#ffd676');rect(183,110,18,17,'#ffc451');rect(180,118,24,13,'#e49b32');rect(177,128,30,5,'#ffcf5d');rect(181,129,21,2,'#fff0a2');rect(185,112,5,11,'#ffeda6');rect(189,133,6,4,'#995226');
 for(const [i,[x,y]] of lamps.entries()){
  const hot=(i===a.side&&['call','run'].includes(a.phase))||a.phase==='won';
  block(x-13,y,26,15,8,'#a6a891','#5f7269','#1b3030');
  rect(x-12,y,24,2,'#667569');rect(x,y+1,2,12,'#465b5b');
  block(x-8,y-10,16,16,7,'#334740','#243536','#0c2929');
  rect(x-5,y-14,10,13,hot?'#fffac3':'#d59b4d');rect(x-3,y-13,5,10,hot?'#ffffff':'#ffd781');
  rect(x-10,y-20,20,4,'#33403c');rect(x-4,y-23,8,3,'#53625a');
  halo(x,y-9,hot?59:25,hot?'#ffcc45cd':'#ffae344f');
  if(hot){
    for(let j=0;j<11;j++){
     const dx=Math.sin((t*.002+j)*1.6)*19;
     rect(x+dx,y-((t*.025+j*7)%42),2,3,'#ffed8a');
    }
    rect(x-5,y-37,10,3,'#fff9c9');rect(x-2,y-40,4,10,'#ffeda8');
  }
 }
 function hero(x,y,foe=false){
  let top=foe?'#602e43':'#cca565',front=foe?'#37283c':'#9e643b';
  if(foe&&a.phase==='break')halo(x,y,36,'#eda549ac');
  rect(x-12,y-1,24,5,'#102c2bc0');
  rect(x-7,y-9,5,10,'#172d39');rect(x+3,y-9,5,10,'#172d39');
  block(x-8,y-15,16,10,4,foe?'#773d4c':'#d08038',foe?'#412437':'#237977','#1b3031');
  rect(x-12,y-16,4,10,top);rect(x+9,y-16,4,10,top);
  block(x-10,y-25,20,11,7,top,front,'#1e2b33');
  rect(x-8,y-23,16,8,foe?'#182531':'#f6c9a1');rect(x-6,y-21,3,3,foe?'#ff635e':'#17323a');rect(x+3,y-21,3,3,foe?'#ff635e':'#17323a');
  if(foe){rect(x-10,y-34,3,6,'#dc8a60');rect(x+7,y-34,3,6,'#dc8a60')}
  else{rect(x-11,y-26,22,3,'#f0be61');rect(x-3,y-29,6,6,'#fff496')}
  rect(x+12,y-24,3,15,'#d2eeed');rect(x+10,y-12,7,3,'#ffc055');
 }
 if(!['pause','won'].includes(a.phase))hero(240,139+Math.sin(t*.003)*2,true);
 hero(a.x,a.y);
 if(['pause','won'].includes(a.phase)){
  for(let i=0;i<30;i++){let r=(t-a.motion)*.043;rect(240+Math.sin(i*4)*r,116+Math.cos(i*4)*r,3,3,i%2?'#ffe68c':'#fffcef')}
 }
 if(!['ready','won','lost'].includes(a.phase))frame=requestAnimationFrame(paintArena);
}
