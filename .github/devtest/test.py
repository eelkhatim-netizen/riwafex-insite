import json,sys,time,base64,subprocess,urllib.request,traceback
import websocket
OUT,PKG=sys.argv[1],sys.argv[2]
PLAN_PDF_B64="JVBERi0xLjMKJZOMi54gUmVwb3J0TGFiIEdlbmVyYXRlZCBQREYgZG9jdW1lbnQgKG9wZW5zb3VyY2UpCjEgMCBvYmoKPDwKL0YxIDIgMCBSCj4+CmVuZG9iagoyIDAgb2JqCjw8Ci9CYXNlRm9udCAvSGVsdmV0aWNhIC9FbmNvZGluZyAvV2luQW5zaUVuY29kaW5nIC9OYW1lIC9GMSAvU3VidHlwZSAvVHlwZTEgL1R5cGUgL0ZvbnQKPj4KZW5kb2JqCjMgMCBvYmoKPDwKL0NvbnRlbnRzIDcgMCBSIC9NZWRpYUJveCBbIDAgMCA4MDAgNTAwIF0gL1BhcmVudCA2IDAgUiAvUmVzb3VyY2VzIDw8Ci9Gb250IDEgMCBSIC9Qcm9jU2V0IFsgL1BERiAvVGV4dCAvSW1hZ2VCIC9JbWFnZUMgL0ltYWdlSSBdCj4+IC9Sb3RhdGUgMCAvVHJhbnMgPDwKCj4+IAogIC9UeXBlIC9QYWdlCj4+CmVuZG9iago0IDAgb2JqCjw8Ci9QYWdlTW9kZSAvVXNlTm9uZSAvUGFnZXMgNiAwIFIgL1R5cGUgL0NhdGFsb2cKPj4KZW5kb2JqCjUgMCBvYmoKPDwKL0F1dGhvciAoYW5vbnltb3VzKSAvQ3JlYXRpb25EYXRlIChEOjIwMjYxMjA2MTczMjEyKzAwJzAwJykgL0NyZWF0b3IgKGFub255bW91cykgL0tleXdvcmRzICgpIC9Nb2REYXRlIChEOjIwMjYxMjA2MTczMjEyKzAwJzAwJykgL1Byb2R1Y2VyIChSZXBvcnRMYWIgUERGIExpYnJhcnkgLSBcKG9wZW5zb3VyY2VcKSkgCiAgL1N1YmplY3QgKHVuc3BlY2lmaWVkKSAvVGl0bGUgKHVudGl0bGVkKSAvVHJhcHBlZCAvRmFsc2UKPj4KZW5kb2JqCjYgMCBvYmoKPDwKL0NvdW50IDEgL0tpZHMgWyAzIDAgUiBdIC9UeXBlIC9QYWdlcwo+PgplbmRvYmoKNyAwIG9iago8PAovRmlsdGVyIFsgL0FTQ0lJODVEZWNvZGUgL0ZsYXRlRGVjb2RlIF0gL0xlbmd0aCAxNzEKPj4Kc3RyZWFtCkdhciciXSpjRD8mNFFLcE1HcE8vY0UnWkpDSSJxTkwlPkhTI3EwWm0yV0VXOzAnYFVKbVAlbFVMSlwxP29CbWhbYG9hNHVhJHFuZSI0aEtIPTdMNUM2LjQ3aCNbWSJPU0REK2FFWj1WNEVyND84T2gxRF9gVT4sS3JTLTEyR3NVKzBSOikvckJjSmYpXmpfLEdaLjBxYC1zdCY9bV5oUWxMM2lzZy04ITF+PmVuZHN0cmVhbQplbmRvYmoKeHJlZgowIDgKMDAwMDAwMDAwMCA2NTUzNSBmIAowMDAwMDAwMDYxIDAwMDAwIG4gCjAwMDAwMDAwOTIgMDAwMDAgbiAKMDAwMDAwMDE5OSAwMDAwMCBuIAowMDAwMDAwMzkyIDAwMDAwIG4gCjAwMDAwMDA0NjAgMDAwMDAgbiAKMDAwMDAwMDcyMSAwMDAwMCBuIAowMDAwMDAwNzgwIDAwMDAwIG4gCnRyYWlsZXIKPDwKL0lEIApbPDhlNDA1ZDI4ZWU3NWRhMDk0YzJjZDNjOThjN2VlY2E1Pjw4ZTQwNWQyOGVlNzVkYTA5NGMyY2QzYzk4YzdlZWNhNT5dCiUgUmVwb3J0TGFiIGdlbmVyYXRlZCBQREYgZG9jdW1lbnQgLS0gZGlnZXN0IChvcGVuc291cmNlKQoKL0luZm8gNSAwIFIKL1Jvb3QgNCAwIFIKL1NpemUgOAo+PgpzdGFydHhyZWYKMTA0MQolJUVPRgo="
R={'steps':[]}
def log(*a):
    s=' '.join(str(x) for x in a);print(s,flush=True);R['steps'].append(s)
for i in range(30):
    try:
        tg=json.load(urllib.request.urlopen('http://127.0.0.1:9222/json'));pages=[t for t in tg if t.get('type')=='page']
        if pages:break
    except Exception as e:pass
    time.sleep(2)
page=pages[0];log('target',page.get('url'))
ws=websocket.create_connection(page['webSocketDebuggerUrl'],timeout=45,suppress_origin=True)
WSURL=page['webSocketDebuggerUrl']
mid=[0];EV=[]
def cmd(method,**params):
    mid[0]+=1;ws.send(json.dumps({'id':mid[0],'method':method,'params':params}))
    while True:
        m=json.loads(ws.recv())
        if m.get('id')==mid[0]:
            if 'error' in m:raise Exception(str(m['error']))
            return m.get('result',{})
        EV.append(m)
def js(expr,aw=True):
    r=cmd('Runtime.evaluate',expression=expr,awaitPromise=aw,returnByValue=True)
    if 'exceptionDetails' in r:
        d=r['exceptionDetails'];return {'__err':(d.get('exception') or {}).get('description') or d.get('text')}
    return r.get('result',{}).get('value')
def shot(n):
    try:
        r=cmd('Page.captureScreenshot',format='png');open(f'{OUT}/{n}.png','wb').write(base64.b64decode(r['data']))
    except Exception as e:log('shot fail',n,e)
def scap(n):subprocess.run(f'adb exec-out screencap -p > {OUT}/{n}.png',shell=True)
def back():
    f=subprocess.run('adb shell dumpsys window | grep -E "mCurrentFocus"',shell=True,capture_output=True,text=True).stdout
    log('focus',f.strip()[:160])
    if 'com.riwafex.insite/' in f and 'Chooser' not in f:return
    subprocess.run('adb shell input keyevent KEYCODE_BACK',shell=True);time.sleep(1)
def click(sel):return js("(()=>{const e=document.querySelector(%s);if(!e)return 'NOTFOUND';e.click();return 'ok'})()"%json.dumps(sel),False)
def tap(sel,fx=.5,fy=.5):
    b=js("(()=>{const e=document.querySelector(%s);if(!e)return null;e.scrollIntoView({block:'center'});const r=e.getBoundingClientRect();return [r.x,r.y,r.width,r.height]})()"%json.dumps(sel),False)
    if not b:return 'NOTFOUND'
    x=b[0]+b[2]*fx;y=b[1]+b[3]*fy
    for t in ['mousePressed','mouseReleased']:cmd('Input.dispatchMouseEvent',type=t,x=x,y=y,button='left',clickCount=1)
    return 'ok'
def wait(expr,sec=60):
    for i in range(sec*2):
        v=js(expr,False)
        if v and not (isinstance(v,dict) and '__err' in v):return v
        time.sleep(.5)
    return None
def step(name,fn):
    try:
        v=fn();log('OK',name,json.dumps(v,ensure_ascii=False)[:600] if v is not None else '')
    except Exception as e:
        log('FAIL',name,repr(e)[:400]);traceback.print_exc()
        if 'Timeout' in repr(e):
            scap('hang_'+name.replace(' ','_'));subprocess.run(f'adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" ',shell=True)
            global ws
            try:
                ws.close()
            except Exception:pass
            ws=websocket.create_connection(WSURL,timeout=45,suppress_origin=True);mid[0]=0
cmd('Runtime.enable');cmd('Page.enable')
wait("!!document.querySelector('.homeband')",40)
js("""(()=>{window.__E=[];window.__N=[];addEventListener('error',e=>__E.push('err '+e.message+' @'+(e.filename||'')+':'+e.lineno));addEventListener('unhandledrejection',e=>__E.push('rej '+String(e.reason&&e.reason.stack||e.reason).slice(0,300)));
 const ce=console.error;console.error=(...a)=>{__E.push('console '+a.map(x=>String(x&&x.stack||x)).join(' ').slice(0,300));ce.apply(console,a)};
 const n=window.InSiteNative;if(n){const w={};for(const k of ['getCells','version','saveFile','shareFiles','openSettings','requestPermissions','httpGet']){if(typeof n[k]==='function')w[k]=(...a)=>{let r;try{r=n[k](...a)}catch(e){__N.push(k+' THREW '+e);throw e}if(k!=='getCells')__N.push(k+'('+a.map(x=>typeof x==='string'&&x.length>120?('<'+x.length+' chars>'):JSON.stringify(x)).join(',')+') => '+JSON.stringify(r));return r}}window.InSiteNative=w}
 return !!n})()""",False)
shot('01_home');scap('01_home_device')
step('native present',lambda: js("typeof window.InSiteNative"))
step('native version',lambda: js("InSiteNative.version()"))
step('native cells',lambda: js("InSiteNative.getCells()"))
# --- new project / survey
step('new project',lambda: click('.homeband [data-a=newP]'))
time.sleep(4);shot('02_newproject');scap('02_newproject_device')
step('hud text',lambda: js("document.querySelector('#mhud')?.innerText"))
step('coords after new',lambda: js("JSON.stringify([document.querySelector('[data-rf=lat]')?.value])"))
step('tap stage add point',lambda: tap('.stageWrap',.4,.5))
time.sleep(3);shot('03_point_dialog')
step('point rows',lambda: js("[...document.querySelectorAll('.ov [data-r=op]')].map(s=>s.value+' '+(s.closest('.rd')?.querySelector('[data-r=rsrp]')?.value||''))",False))
step('save point',lambda: js("(()=>{const b=[...document.querySelectorAll('.ov footer button')].find(b=>/حفظ|Save/.test(b.textContent));if(!b)return 'nobtn';b.click();return 'ok'})()",False))
time.sleep(2);shot('04_after_point')
step('points count',lambda: js("document.querySelectorAll('.stage .pt').length"))
# plan import (PDF) through the same code path the picker uses
step('pdfjs bundled',lambda: js("""(async()=>{await new Promise((r,j)=>{const s=document.createElement('script');s.src='lib/pdf.min.js';s.onload=r;s.onerror=()=>j('load');document.head.appendChild(s)});
  pdfjsLib.GlobalWorkerOptions.workerSrc=new URL('lib/pdf.worker.min.js',location.href).href;const b=atob('%s');const a=new Uint8Array(b.length);for(let i=0;i<b.length;i++)a[i]=b.charCodeAt(i);
  const d=await pdfjsLib.getDocument({data:a}).promise;const pg=await d.getPage(1);const v=pg.getViewport({scale:1});return [d.numPages,v.width,v.height]})()"""%PLAN_PDF_B64))
step('file chooser opens',lambda: click('.bar [data-w=imp]'))
time.sleep(1);shot('05_import_menu')
step('pick plan',lambda: tap('.ov [data-w=qplan]'))
time.sleep(3);scap('06_picker_device');back();time.sleep(2)
# --- OCR engine
step('ocr',lambda: js("""(async()=>{await new Promise((r,j)=>{const s=document.createElement('script');s.src='ocr/tesseract.min.js';s.onload=r;s.onerror=()=>j('load');document.head.appendChild(s)});
 const base=new URL('ocr/',location.href).href;const w=await Tesseract.createWorker('eng',1,{workerPath:base+'worker.min.js',corePath:base,langPath:base+'eng-traineddata.woff2#',gzip:true,workerBlobURL:false});
 const c=document.createElement('canvas');c.width=300;c.height=60;const g=c.getContext('2d');g.fillStyle='#fff';g.fillRect(0,0,300,60);g.fillStyle='#000';g.font='32px sans-serif';g.fillText('RSRP -84',10,42);
 const {data}=await w.recognize(c);await w.terminate();return data.text})()"""))
# --- tower database through the native bridge (invalid key: checks network + bridge + JSON)
step('ocid bridge',lambda: js("""new Promise(r=>{window.__httpCb=(i,c,b)=>r([c,b.slice(0,300)]);InSiteNative.httpGet('t1','https://opencellid.org/cell/getInArea?key=test&BBOX=21.534,39.163,21.552,39.182&mcc=420&mnc=1&radio=LTE&limit=5&format=json');setTimeout(()=>r('timeout'),30000)})"""))
step('ocid bridge blocks other hosts',lambda: js("""new Promise(r=>{window.__httpCb=(i,c,b)=>r([c,b.slice(0,200)]);InSiteNative.httpGet('t2','https://example.com/');setTimeout(()=>r('timeout'),20000)})"""))
# --- reports on the sample project
step('home',lambda: click('[data-w=home]'));time.sleep(2)
step('sample',lambda: click('.homeband [data-a=sampleP]'));time.sleep(3)
step('report tab',lambda: click('#sheet [data-v=report]'));time.sleep(2)
step('site field',lambda: js("(()=>{const i=document.querySelector('[data-rf=site]');i.value='Device Test Site';i.dispatchEvent(new Event('input',{bubbles:true}));return 'ok'})()",False))
step('generate',lambda: click('#rGen'))
step('report ready',lambda: wait("!document.querySelector('#rOut').hidden&&document.querySelector('#rOut iframe').srcdoc.length",60))
shot('07_report')
for fmt in ['pdf','docx','img','html']:
    step('select '+fmt,lambda: click(f'.xbar [data-xf={fmt}]'))
    step('download '+fmt,lambda: click('.xbar [data-xa=dl]'))
    t0=time.time();wait("!document.querySelector('.xbar [data-xa=dl]').disabled",150);log('time',fmt,round(time.time()-t0,1))
    time.sleep(3);scap(f'08_after_dl_{fmt}_device');back();time.sleep(2)
step('share pdf',lambda:(click('.xbar [data-xf=pdf]'),click('.xbar [data-xa=share]')))
wait("!document.querySelector('.xbar [data-xa=share]').disabled",150);time.sleep(3);scap('09_share_sheet_device');back();time.sleep(2)
step('share img',lambda:(click('.xbar [data-xf=img]'),click('.xbar [data-xa=share]')))
wait("!document.querySelector('.xbar [data-xa=share]').disabled",150);time.sleep(3);scap('10_share_img_device');back();time.sleep(2)
# design + acceptance reports
step('quick export from survey',lambda:(click('#sheet .srow button:nth-child(1)'),click('#sheet [data-v=survey]')));time.sleep(2)
step('qrep',lambda: click('.bar [data-w=qrep]'))
step('qrep ready',lambda: wait("document.querySelector('.ov iframe')&&!document.querySelector('.ov iframe').hidden&&document.querySelector('.ov iframe').srcdoc.length",60))
shot('11a_qrep')
step('qrep share docx',lambda:(click('.ov .xbar [data-xf=docx]'),click('.ov .xbar [data-xa=share]')))
wait("!document.querySelector('.ov .xbar [data-xa=share]').disabled",120);time.sleep(3);scap('11b_qrep_share_device');back();time.sleep(1)
js("document.querySelector('.ov [data-x]')?.click()",False)
step('donor auto card',lambda:(click('#sheet .srow button:nth-child(3)'),time.sleep(2),js("document.querySelector('[data-w=ocidsave]')?'need token':document.querySelector('#tb .card h2')?.textContent",False))[2])
shot('11c_donor')
step('design stage',lambda: click('#sheet .srow button:nth-child(2)'));time.sleep(2);shot('11_design')
step('design report',lambda: click('#tb [data-d=drep][data-v=en]'));time.sleep(4);shot('12_design_report')
step('design pdf dl',lambda:(click('.ov .xbar [data-xf=pdf]'),click('.ov .xbar [data-xa=dl]')))
wait("!document.querySelector('.ov .xbar [data-xa=dl]').disabled",150);time.sleep(3);back();time.sleep(1)
js("document.querySelector('.ov [data-x]')?.click()",False)
step('donor stage',lambda: click('#sheet .srow button:nth-child(3)'));time.sleep(2);shot('13_donor')
step('accept stage',lambda: click('#sheet .srow button:nth-child(4)'));time.sleep(2);shot('14_accept')
step('accept report',lambda: click('#tb [data-d=arep][data-v=en]'));time.sleep(4)
step('accept docx dl',lambda:(click('.ov .xbar [data-xf=docx]'),click('.ov .xbar [data-xa=dl]')))
wait("!document.querySelector('.ov .xbar [data-xa=dl]').disabled",150);time.sleep(3);back();time.sleep(1)
js("document.querySelector('.ov [data-x]')?.click()",False)
step('export project json',lambda: js("(()=>{const b=document.querySelector('[data-a=expP]');if(!b)return 'nobtn';b.click();return 'ok'})()",False));time.sleep(3);back()
step('lang en',lambda: click('#btnLang'));time.sleep(2);shot('15_english')
step('theme',lambda: js("(()=>{const s=document.querySelector('.thsel2');s.value='field-light';s.dispatchEvent(new Event('change',{bubbles:true}));return 'ok'})()",False));time.sleep(1);shot('16_light')
step('menu',lambda: click('#btnMenu'));time.sleep(1);shot('17_menu')
R['errors']=js("window.__E",False);R['native']=js("window.__N",False)
json.dump(R,open(f'{OUT}/result.json','w'),ensure_ascii=False,indent=1)
print(json.dumps(R,ensure_ascii=False,indent=1)[:6000])
