const fs=require('fs'); const path=require('path');
const ROOT='/Users/wanzichanpinjingli/Desktop/zhishanxinli_v2.0/miniprogram';
const buyer=fs.readFileSync('/tmp/zs_buyer_token.txt','utf8').trim();
const listener=fs.readFileSync('/tmp/zs_newuser_token.txt','utf8').trim();
const storage={zs_token:buyer};
const logs=[];
global.wx={
  getStorageSync:(k)=>storage[k]||'', setStorageSync:(k,v)=>{storage[k]=v;}, removeStorageSync:(k)=>{delete storage[k];},
  request:(o)=>{
    const opts={method:o.method||'GET',headers:o.header||{}};
    if(o.method && o.method!=='GET' && o.data) opts.body=JSON.stringify(o.data);
    fetch(o.url,opts).then(async r=>{const t=await r.text(); let d; try{d=JSON.parse(t)}catch(e){d=t} o.success&&o.success({statusCode:r.status,data:d});}).catch(e=>o.fail&&o.fail(e));
  },
  showToast:(o)=>{logs.push(['toast',o.title]);}, showModal:(o)=>{logs.push(['modal',o.title]); if(o.success) o.success({confirm:true});},
  showLoading:()=>{}, hideLoading:()=>{}, setNavigationBarTitle:()=>{},
  navigateTo:(o)=>{logs.push(['navigateTo',o.url]);}, redirectTo:(o)=>{logs.push(['redirectTo',o.url]);}, switchTab:()=>{}, reLaunch:()=>{}, navigateBack:()=>{}, makePhoneCall:()=>{}
};
let captured;
global.Page=(cfg)=>{captured=cfg;};
function applyPath(obj,p,v){const parts=p.split('.');let cur=obj;for(let i=0;i<parts.length-1;i++){if(cur[parts[i]]==null)cur[parts[i]]={};cur=cur[parts[i]];}cur[parts[parts.length-1]]=v;}
function load(page){captured=null;delete require.cache[require.resolve(path.join(ROOT,'pages',page,page+'.js'))];require(path.join(ROOT,'pages',page,page+'.js'));const cfg=captured;const inst=Object.assign({},cfg);inst.data=JSON.parse(JSON.stringify(cfg.data||{}));inst.setData=function(patch,cb){Object.keys(patch).forEach(k=>{if(k.includes('.'))applyPath(this.data,k,patch[k]);else this.data[k]=patch[k];});if(cb)cb();};return inst;}
const wait=ms=>new Promise(r=>setTimeout(r,ms));
async function api(pathname,opt={}){const r=await fetch('http://127.0.0.1:8080'+pathname,{method:opt.method||'GET',headers:Object.assign({'Content-Type':'application/json','Authorization':'Bearer '+(opt.token||buyer)},opt.headers||{}),body:opt.body?JSON.stringify(opt.body):undefined});return r.json();}
(async()=>{
  const out={};
  // 1 listener page
  let p=load('listener'); p.onLoad({id:21}); await wait(900);
  out.listener={error:p.data.error,name:p.data.item.name,certs:p.data.item.certificates,cta:p.data.ctaText};
  p.goPay(); out.listenerGoto=logs.filter(l=>l[0]==='navigateTo').pop();
  // 2 listen-pay: create order + pay
  storage.zs_token=buyer;
  p=load('listen-pay'); p.onLoad({counselorId:21,packageId:4,mode:'VOICE'}); await wait(900);
  out.listenPayBefore={error:p.data.error,pkg:p.data.pkg,payText:p.data.payText,mode:p.data.selectedMode};
  await p.onPay(); await wait(2800);
  const redir=logs.filter(l=>l[0]==='redirectTo').pop(); out.payRedirect=redir;
  const m=/id=(\d+)/.exec(redir?redir[1]:''); const orderId=m?Number(m[1]):null; out.orderId=orderId;
  if(orderId){
    const od=await api('/api/v1/app/orders/'+orderId,{token:buyer}); out.orderAfterPay={status:od.data.status,paid:od.data.paidAmountCent,counselor:od.data.counselorName,conversationId:od.data.conversation&&od.data.conversation.conversationId};
  }
  // 3 counselor workbench + dispatches accept
  storage.zs_token=listener;
  let wb=load('counselor-workbench'); wb.onShow(); await wait(700);
  out.workbench={error:wb.data.error,greeting:wb.data.greeting,online:wb.data.online,orders:wb.data.todos.listeningOrders,income:wb.data.today.incomeText};
  let dp=load('counselor-dispatches'); dp.data.active='WAITING'; dp.onShow(); await wait(700);
  out.dispatchWaitingBefore=dp.data.items.map(i=>({id:i.dispatchId,canAccept:i.canAccept,user:i.userNickname,orderStatus:i.orderStatusLabel}));
  const target=dp.data.items.find(i=>i.canAccept);
  if(target){ await dp.accept({currentTarget:{dataset:{id:target.dispatchId}}}); await wait(900); out.acceptLogs=logs.filter(l=>l[0]==='navigateTo').slice(-1)[0]; }
  const chatLog=logs.filter(l=>l[0]==='navigateTo').slice(-1)[0];
  const sid=chatLog? Number((/sessionId=(\d+)/.exec(chatLog[1])||[])[1]) : (out.orderAfterPay&&out.orderAfterPay.conversationId);
  out.sessionId=sid;
  if(sid){
    const ended=await api('/api/v1/app/sessions/'+sid+'/end',{token:listener,method:'POST',body:{}});
    out.endResult={code:ended.code,msg:ended.msg,status:ended.data&&ended.data.orderStatus};
  }
  // 4 buyer evaluates via order-detail page
  storage.zs_token=buyer;
  if(orderId){
    const od=load('order-detail'); od.onLoad({id:orderId}); await wait(800);
    out.orderBeforeEval=od.data.order.status;
    od.data.evalContent='很耐心的倾听，帮助很大'; od.data.evalRating=5; od.data.evalAnonymous=false;
    await od.submitEval(); await wait(1200);
    const od2=await api('/api/v1/app/orders/'+orderId,{token:buyer}); out.orderAfterEval=od2.data.status;
  }
  // 5 counselor packages page list
  storage.zs_token=listener;
  let pk=load('counselor-packages'); pk.onShow(); await wait(700);
  out.packages={error:pk.data.error,count:pk.data.items.length,names:pk.data.items.map(i=>i.name)};
  console.log(JSON.stringify(out,null,2));
})().catch(e=>{console.error('HARNESS ERROR',e);process.exit(1);});
