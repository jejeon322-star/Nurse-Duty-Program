import React,{useState as state,useEffect} from 'react'
import {createRoot} from 'react-dom/client'
import './style.css'

type Finding={id:string,type:string,rule:string,date:string,detail:string}
type Analysis={month:string,staff:{id:string,role:string,years:number,shifts:string[],counts:Record<string,number>,balance:number,weekends:number}[],coverage:{date:string,shift:string,assigned:number,effective:number,required:number,missing:string[]}[],findings:Finding[]}
type Pair={a:string,b:string}
type Score={offline?:boolean,p:number,diff:Record<string,number>,report:{source:string,winner:string,rows:number}}
const codes=['D','E','N','O','AL','S','C','M']
const colors=['위반','미확인','검토']
const dow='일월화수목금토'
async function api(path:string,payload?:object){
 const r=await fetch('/api/'+path,payload instanceof FormData?{method:'POST',body:payload}:payload?{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(payload)}:{})
 if(!r.ok)throw Error(r.status===413?'파일 용량은 2MB 이하여야 합니다.':(await r.json().catch(()=>({}))).error||'요청을 처리하지 못했습니다.')
 return r.status===204||path==='vote'?null:r.json()
}
function Chip({v}:{v:string}){return <span className={'chip '+v}>{v}</span>}
function Dashboard(){
 const [data,set]=state<Analysis>(),[name,rename]=state(''),[error,fail]=state(''),[busy,wait]=state(false)
 const [month,select]=state('2027-01'),[tab,show]=state(0),[q,search]=state(''),[filter,choose]=state('')
 async function load(file?:File){
  wait(true);fail('')
  try{
   const fd=new FormData()
   if(file)fd.append('file',file)
   const d=await api(file?'audit':'demo',file?fd:undefined)
   set(d);rename(file?file.name:'가상 51병동');select(d.month);show(d.findings.length?1:0);search('');choose('')
  }catch(e){fail((e as Error).message)}finally{wait(false)}
 }
 useEffect(()=>{load()},[])
 const days=data?.staff[0].shifts.map((_,i)=>new Date(data.month+'-01T12:00:00').getDay()+i)||[]
 const matches=(s:string)=>s.toLowerCase().includes(q.trim().toLowerCase())
 const problems=data?.findings.filter(f=>(!filter||f.type===filter)&&matches([f.id,f.rule,f.date,f.detail].join(' ')))||[]
 const count=(kind:string)=>data?.findings.filter(f=>f.type===kind).length||0
 return <>
 <section className="row"><div><small>근무표 검증　/　{name}</small><h1>{data?.month.replace('-','년 ')}월 근무표</h1></div>
 <div className="row"><button disabled={busy} onClick={()=>load()}>예제 다시 보기</button><label className="btn">↑ 엑셀 불러오기<input type="file" accept=".xlsx" disabled={busy} onChange={e=>{let f=e.target.files?.[0];if(f)load(f);e.target.value=''}}/></label></div></section>
 {error&&<p role="alert">{error} 기존 분석은 유지했습니다.</p>}
 {busy&&<p>근무표를 검사하고 있습니다…</p>}
 <details><summary>양식 다운로드 및 검사 기준</summary><div className="row"><a href="/api/template?demo=true">23명 예제 엑셀 ↓</a><input type="month" value={month} onChange={e=>select(e.target.value)}/><a href={'/api/template?month='+month}>선택한 달 빈 양식 ↓</a></div>
 <p>직원 ID는 가명으로 입력하세요. 근무표 시트는 전월 10일과 다음 달 5일을 포함합니다. 인력 시트에서 공휴일과 필수 인원, 대체자 ID를 지정하세요. 업로드한 원본은 별도 보관하지 않습니다.</p>
 <p>51병동 기준 · 연속 7일 중 휴무 2일 이상 · 11시간 휴식 · 월 N 최대 6회 · 전담 N 14회 + 연차 1회 · 퐁당퐁당 1회 검토, 2회 이상 위반. 현재 조합의 검사 결과이며 의료 안전 판정이 아닙니다.</p></details>
 {data&&<>
 <div className="cards">{['등록 인원',...colors].map((c,i)=><button key={c} className={'stat t'+i} onClick={()=>{show(i?1:0);choose(i?c:'');search('')}}>{c}<strong>{i?count(c):data.staff.length}<small>{i?'건':'명'}</small></strong></button>)}</div>
 <article><div className="row toolbar"><div className="tabs">{['월간 근무표','검사 내역','일별 인력'].map((t,i)=><button key={t} className={tab===i?'active':''} onClick={()=>{show(i);search('');choose('')}}>{t}</button>)}</div><div className="row">{tab===1&&<select value={filter} onChange={e=>choose(e.target.value)}><option value="">전체 판정</option>{colors.map(s=><option key={s}>{s}</option>)}</select>}<input placeholder={['직원 ID · 유형','날짜 · 규칙 · ID','날짜 · 근무'][tab]} value={q} onChange={e=>search(e.target.value)}/></div></div>
 <div className="scroll">
 {tab===0?<table><thead><tr><th>직원 ID</th><th>유형</th>{days.map((d,i)=><th key={i} className={d%7===0?'sun':d%7===6?'sat':''}>{i+1}<br/>{dow[d%7]}</th>)}{[...codes,'추정 잔여 AL','주말'].map(c=><th key={c}>{c}</th>)}</tr></thead>
 <tbody>{data.staff.filter(s=>matches(s.id+' '+s.role)).map(s=><tr key={s.id}><td>{s.id} · {s.years}년</td><td>{s.role}</td>{s.shifts.map((v,i)=>{
 const note=data.findings.filter(f=>f.id===s.id&&Number(f.date.slice(-2))===i+1)
 return <td key={i} title={note.map(f=>f.rule).join(', ')} className={note.length?'mark':''}><Chip v={v}/></td>})}{codes.map(c=><td key={c}>{s.counts[c]||0}</td>)}<td>{s.balance}</td><td>{s.weekends}</td></tr>)}</tbody></table>
 :tab===1?problems.length?<table className="wide"><thead><tr>{['판정','날짜','대상','규칙','근거'].map(t=><th key={t}>{t}</th>)}</tr></thead><tbody>{problems.map((f,i)=><tr key={i}>{[f.type,f.date,f.id,f.rule,f.detail].map((x,j)=><td key={j}>{x}</td>)}</tr>)}</tbody></table>:<p className="empty">{data.findings.length?'조건에 맞는 항목이 없습니다.':'검사한 항목에서 문제가 발견되지 않았습니다.'}</p>
 :<table className="wide"><thead><tr>{['날짜','근무','실제 출근','유효 인원','필수 인원','차지 배정'].map(x=><th key={x}>{x}</th>)}</tr></thead><tbody>{data.coverage.filter(c=>matches(c.date+' '+c.shift)).map(c=><tr key={c.date+c.shift}><td>{c.date}</td><td><Chip v={c.shift}/></td><td>{c.assigned}</td><td>{c.effective}</td><td>{c.required}</td><td>{c.missing.length?c.missing.join(', ')+' 부족':'충족'}</td></tr>)}</tbody></table>}
 </div><footer>{tab===0?'D 데이　E 이브닝　N 나이트　O 휴무　AL 연차　S 관리　C 소독　M 미드　·　추정 잔여 AL은 12 + 근속연수 − 당월 AL입니다.':tab===1?'미확인은 자료 보완이 필요합니다. 검토는 예외 사유를 확인하세요.':'교육생은 유효 인원에서 제외합니다. 4인 이상은 A·B·C, 2~3인은 A·BC 기준입니다.'}</footer></article>
 </>}
 </>
}

function Survey(){
 const [pair,set]=state<Pair>(),[choice,pick]=state(''),[reason,why]=state('rest'),[ok,agree]=state(false),[score,result]=state<Score>(),[msg,tell]=state(''),[busy,wait]=state(false)
 async function next(){try{set(await api('pair'));pick('');result(undefined);tell('')}catch{tell('새 사례를 가져오지 못했습니다.')}}
 useEffect(()=>{next()},[])
 async function vote(){
  wait(true)
  try{
   let participant=localStorage.getItem('anonymous')||crypto.randomUUID()
   localStorage.setItem('anonymous',participant)
   await api('vote',{...pair,participant,choice,reason,consent:ok});tell('응답을 저장했습니다.')
   try{result(await api('compare',pair))}catch{tell('응답은 저장했습니다. 모델 연결을 확인하세요.')}
  }catch(e){tell((e as Error).message)}finally{wait(false)}
 }
 return <section className="survey"><small>선호도 실험　/　가상 2주 근무</small><h1>어떤 근무표를 더 선호하나요?</h1><p>월요일부터 14일 동안 D 4회, E 4회, O 6회입니다. 규칙 위반이 있을 수 있는 비교용 예시입니다.</p>
 {pair&&<article>{[pair.a,pair.b].map((s,i)=><div className="choice" key={i}><strong>{'AB'[i]}</strong>{[...s].map((v,j)=><label key={j}>{'월화수목금토일'[j%7]}<Chip v={v}/></label>)}</div>)}
 <div className="row">{['A','TIE','B'].map((c,i)=><button disabled={!!msg} key={c} className={choice===c?'btn':''} onClick={()=>pick(c)}>{['A 선호','비슷함','B 선호'][i]}</button>)}<select value={reason} onChange={e=>why(e.target.value)}>{['rest','changes','weekend','other'].map((v,i)=><option value={v} key={v}>{['연속 휴무','교대 전환','주말','기타'][i]}</option>)}</select></div>
 <p><label><input type="checkbox" checked={ok} onChange={e=>agree(e.target.checked)}/> 브라우저별 임의 ID와 선택·이유를 로컬 DB에 저장하고 모델 실험에 사용하는 데 동의합니다.</label></p>
 <div className="row"><button className="btn" disabled={!choice||!ok||!!msg||busy} onClick={vote}>응답 저장</button><button disabled={busy} onClick={next}>다음 사례 →</button></div>
 <p>{msg}</p>{score&&(score.offline?<p>모델 서버 연결 안 됨</p>:<aside><b>{score.report.source==='synthetic'?'합성 데이터 시연 · 실제 선호도 아님':'설문 실험 모델'}　/　A 선택 추정 {(100*score.p).toFixed(1)}%</b><p>{score.report.winner} · {score.report.rows}쌍 · 동률 제외</p>특징 차이 (A − B)　{Object.entries(score.diff).map(([k,v])=>k+' '+v).join(' · ')}</aside>)}</article>}
 <p><a href="/api/votes">로컬 평가 데이터 CSV 다운로드</a></p></section>
}
function App(){
 const [page,switchTo]=state(0)
 return <><header><b><i>+</i> DutyOn <em>Check</em></b><nav>{['근무표 분석','선호도 실험'].map((s,i)=><button className={page===i?'active':''} key={s} onClick={()=>switchTo(i)}>{s}</button>)}</nav><small>●　로컬 실험실</small></header><main><div hidden={page!==0}><Dashboard/></div>{page===1&&<Survey/>}</main></>
}
createRoot(document.getElementById('root')!).render(<App/>)

