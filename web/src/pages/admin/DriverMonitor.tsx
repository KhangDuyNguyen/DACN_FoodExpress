import {displayTime as time, gpsAge} from './monitorTime'
import "./DriverPins.css"
import { useLayoutEffect, useEffect, useRef, useState } from 'react'
import { Alert, Empty, Select, Tag } from 'antd'
import DispatchLab from './DispatchLab'
import { ScoreTable } from './ScoreTable'
import type { Entry } from './dispatchSimulation'
import './Dispatch.css'
import { api } from '../../api/client'
import type { Map as StreetMap, Marker } from '@vietmap/vietmap-gl-js'

type Driver = { id:number; online:boolean; state:string; stale:boolean; lat:number|null; lng:number|null; updated:string|null; orderId:number|null; code:string|null }
type Round = { offerId:number|null; orderId:number; at:string; winner:number|null; entries:Entry[] }
type View = { now:string; drivers:Driver[]; decisions:Round[]; outcomes:{id:number;status:string;respondedAt:string|null;expiresAt:string|null}[] }
const labels:Record<string,string> = {
 EXPIRED:'Hết hạn', OFFERED:'Đang chờ', ACCEPTED:'Đã nhận', CANCELLED:'Đã hủy', READY:'Sẵn sàng nhận đơn', OFFER:'Chờ tài xế nhận đơn', BUSY:'Đang thực hiện đơn', GPS:'GPS cũ hoặc thiếu', ACCOUNT:'Tài khoản không hoạt động',
 APPROVAL:'Chưa duyệt', OFFLINE:'Ngoại tuyến', REJECTED:'Đã từ chối', COOLDOWN:'Chưa thể mời lại',
 SELECTED:'Được chọn', RECHECK_FAILED:'Không qua kiểm tra lại', LOWER_PRIORITY:'Ưu tiên thấp hơn',
}
const colors:Record<string,string> = { READY:'#15803d', OFFER:'#d97706', BUSY:'#2563eb' }
const color = (d:Driver) => d.stale ? '#64748b' : colors[d.state] ?? '#64748b'

const key = import.meta.env.VITE_VIETMAP_TILEMAP_KEY
const sdk = () => import('../customer/tracking/vietmapSdk')

const located = (d:Driver) => d.lat!=null && d.lng!=null && Math.abs(d.lat)<=90 && Math.abs(d.lng)<=180 && !!d.updated
type Focus = {lat:number;lng:number}
const job=(d:Driver)=>labels[d.state]??d.state
function PinCard({driver,now,map,close}:{driver:Driver;now:string;map:StreetMap;close?:()=>void}){
 const card=useRef<HTMLDivElement>(null)
 const {lat,lng}=driver
 useLayoutEffect(()=>{
   const el=card.current!
   const update=()=>{
     const {x,y}=map.project([lng!,lat!])
     const {clientWidth:w,clientHeight:h}=map.getContainer()
     el.style.left=Math.max(6,Math.min(w-el.offsetWidth-6,x-el.offsetWidth/2))+'px'
     const top=y>el.offsetHeight+30?y-el.offsetHeight-26:y+26
     el.style.top=Math.max(6,Math.min(h-el.offsetHeight-6,top))+'px'
   }
   update()
   const observer=new ResizeObserver(update)
   observer.observe(el)
   map.on('move',update)
   map.on('resize',update)
   return ()=>{observer.disconnect();map.off('move',update);map.off('resize',update)}
 },[map,lat,lng])
 useEffect(()=>{
   if(!close)return
   const escape=(e:KeyboardEvent)=>{if(e.key==='Escape')close()}
   document.addEventListener('keydown',escape)
   return ()=>document.removeEventListener('keydown',escape)
 },[close])
 return <div ref={card} role={close?'dialog':'tooltip'} aria-label={'Tài xế #'+driver.id} className="fe-pin-card">
   <div className="fe-pin-heading"><i style={{background:color(driver)}}/>Tài xế #{driver.id}
   {close&&<button type="button" aria-label="Đóng thông tin tài xế" onClick={close}>×</button>}</div>
   {close&&<div>Kết nối · {driver.online?'Trực tuyến':'Ngoại tuyến'}</div>}
   <div>{job(driver)}</div>
   <div style={{color:driver.stale?'#92400e':'#475569'}}>{driver.stale?'GPS cũ':'GPS mới'} · {gpsAge(driver.updated,now)}</div>
   {close&&<><div>{time(driver.updated)}</div><div className="fe-pin-order">{driver.code??(driver.orderId?'Đơn #'+driver.orderId:'Không có đơn')}</div></>}
 </div>
}

function FleetMap({drivers, select, focus,selected,now}:{selected?:number;now:string;focus?:Focus;drivers:Driver[];select:(id?:number)=>void}) {
 const [hover,setHover]=useState<number>()
 const detail=drivers.find(d=>d.id===selected&&located(d))
 const hint=drivers.find(d=>d.id===hover&&located(d))
 const container=useRef<HTMLDivElement>(null)
 const pins=useRef(new Map<number,Marker>())
 const [map,setMap]=useState<StreetMap>()
 const [error,setError]=useState(false)
 const fitted=useRef(false)
 const [fit,requestFit]=useState(0)
 useEffect(()=>{
   if(map && focus) map.easeTo({center:[focus.lng,focus.lat],zoom:15,duration:400})
 },[focus,map])
 useEffect(()=>{
   if(!key) return
   let disposed=false
   let current:StreetMap|undefined
   const markers=pins.current
   const timer=setTimeout(()=>{if(!disposed)setError(true)},15000)
   sdk().then(({default:gl})=>{
     if(disposed || !container.current) return
     const style=new URL('https://maps.vietmap.vn/maps/styles/tm/style.json')
     style.searchParams.set('apikey',key)
     const instance=new gl.Map({container:container.current,style:style.href,center:[106.7,10.8],zoom:12})
     current=instance
     instance.on('load',()=>{if(!disposed){clearTimeout(timer);setMap(instance);setError(false)}})
     instance.on('error',()=>{if(!disposed)setError(true)})
   }).catch(()=>{if(!disposed)setError(true)})
   return ()=>{disposed=true;clearTimeout(timer);markers.forEach(m=>m.remove());markers.clear();current?.remove()}
 },[])
 useEffect(()=>{
   if(!map)return
   let cancelled=false
   const valid=drivers.filter(located)
   pins.current.forEach((pin,id)=>{if(!valid.some(d=>d.id===id)){pin.remove();pins.current.delete(id)}})
   sdk().then(({default:gl})=>{
     if(cancelled)return
     setHover(id=>valid.some(d=>d.id===id)?id:undefined)
     const bounds=new gl.LngLatBounds()
     for(const d of valid){
       const position:[number,number]=[d.lng!,d.lat!]
       bounds.extend(position)
       let pin=pins.current.get(d.id)
       if(!pin){
         const button=document.createElement('button')
         button.type='button'
         button.className='fe-driver-pin'
         button.dataset.driver=String(d.id)
         button.onpointerenter=e=>{if(e.pointerType==='mouse')setHover(d.id)}
         button.onpointerleave=()=>setHover(undefined)
         button.onclick=()=>{setHover(undefined);select(d.id)}
         pin=new gl.Marker({element:button}).setLngLat(position).addTo(map)
         pins.current.set(d.id,pin)
       }
       const last=pin.getLngLat()
       if(last.lat!==position[1] || last.lng!==position[0])pin.setLngLat(position)
       pin.getElement().style.backgroundColor=color(d)
       pin.getElement().setAttribute('aria-label','Tài xế #'+d.id+' · '+job(d)+(d.stale?' · GPS cũ':''))
     }
     if(valid.length&&!fitted.current){map.fitBounds(bounds,{padding:45,maxZoom:15,duration:0});fitted.current=true}
   })
   return ()=>{cancelled=true}
 },[drivers,map,select,fit])
 if(!key)return <Alert type="info" showIcon message="Chưa bật bản đồ. Danh sách vẫn cập nhật qua API."/>
 return <>{!map && !error && <p role="status">Đang tải bản đồ. Bạn có thể xem danh sách tài xế bên dưới.</p>}{error&&<Alert type="warning" message="Không tải được bản đồ. Xem danh sách bên dưới."/>}<div className="fe-fleet-map" style={{position:'relative',minWidth:0}}>
   <div ref={container} style={{height:400}}/>
   {map&&detail&&<PinCard driver={detail} now={now} map={map} close={()=>select(undefined)}/>}
   {map&&hint&&!detail&&<PinCard driver={hint} now={now} map={map}/>}
 </div><button disabled={!map||!drivers.some(located)} onClick={()=>{fitted.current=false;requestFit(n=>n+1)}}>Xem tất cả vị trí</button></>
}

const tabs = [
  { id:'live', name:'Trực tuyến' },
  { id:'explain', name:'Giải thích gán đơn' },
  { id:'lab', name:'Dispatch Lab' },
] as const
type Tab = typeof tabs[number]['id']
const filters = {
  ALL:'Tất cả', ONLINE:'Trực tuyến', READY:'Sẵn sàng', OFFER:'Chờ phản hồi', BUSY:'Đang giao',
  STALE:'GPS cũ', MISSING:'Thiếu vị trí',
}
type Filter = keyof typeof filters

function matches(d:Driver, filter:Filter) {
  switch(filter){
    case 'ALL': return true
    case 'ONLINE': return d.online
    case 'STALE': return located(d) && d.stale
    case 'MISSING': return !located(d)
    default: return d.state === filter
  }
}

function Live({view,explain}:{view?:View;explain:(orderId:number)=>void}) {
  const [filter,setFilter]=useState<Filter>('ALL')
  const [query,setQuery]=useState('')
  const [selected,select]=useState<number>()
  const [focus,setFocus]=useState<Focus>()
  const all=view?.drivers??[]
  const drivers=all.filter(d=>matches(d,filter) && String(d.id).includes(query.trim().replace(/^#/u,'')))
  const current=drivers.find(d=>d.id===selected)
  function changeFilter(k:Filter){
    setFilter(k)
    select(undefined)
    setFocus(undefined)
  }
  return <>
    <div className="dispatch-stats">
      {(Object.keys(filters) as Filter[]).filter(k=>k!=='ALL').map(k=>
        <button key={k} aria-pressed={k===filter} onClick={()=>changeFilter(k===filter?'ALL':k)}>
          <span>{filters[k]}</span><b style={{color:colors[k]??'#475569'}}>{view?all.filter(d=>matches(d,k)).length:'—'}</b>
        </button>)}
    </div>
    <div className="dispatch-panel">
      <div className="dispatch-tools">
        <label>Lọc tài xế<select value={filter} onChange={e=>changeFilter(e.target.value as Filter)}>
          {Object.entries(filters).map(([k,label])=><option key={k} value={k}>{label}</option>)}
        </select></label>
        <label>Tìm mã tài xế<input type="search" placeholder="VD: #15" value={query}
          onChange={e=>{setQuery(e.target.value);select(undefined);setFocus(undefined)}}/></label>
        <button className="dispatch-button" onClick={()=>{setQuery('');changeFilter('ALL')}}>Bỏ lọc</button>
      </div>
      <ul className="fe-driver-legend" aria-label="Chú thích màu tài xế">
        {['READY','OFFER','BUSY','STALE'].map(k=><li key={k}><i style={{background:colors[k]??'#64748b'}}/>{filters[k as Filter]}</li>)}
      </ul>
      <FleetMap selected={selected} now={view?.now??''} focus={focus} drivers={drivers} select={select}/>
      {view&&!drivers.some(located)&&<p>Không có vị trí hợp lệ để hiển thị trong danh sách này.</p>}
      {current&&(!key||!located(current))&&<Alert type="info" message={'Tài xế #'+current.id+' · '+job(current)+' · '+(located(current)?gpsAge(current.updated,view!.now):'Chưa có vị trí hiển thị')+' · '+(current.code??'Không có đơn')}/>}
    </div>
    <div className="dispatch-panel">
      <h3>Danh sách tài xế {view&&'('+drivers.length+')'}</h3>
      <p>Tài xế ngoại tuyến chỉ xuất hiện khi còn đơn. Vị trí có thể bị ẩn do trạng thái tài khoản.</p>
      {!drivers.length&&<Empty description={!view?'Chưa có dữ liệu':!all.length?'Chưa có tài xế trực tuyến hoặc đang giao':'Không có tài xế phù hợp'}/>}
      {drivers.map(d=><div key={d.id} className="dispatch-driver">
        <button aria-pressed={selected===d.id} onClick={()=>{select(d.id);setFocus(located(d)?{lat:d.lat!,lng:d.lng!}:undefined)}}>Tài xế #{d.id}</button>
        <Tag color={color(d)}>{job(d)}</Tag>
        {!d.online&&'Ngoại tuyến'}
        <span>{!located(d)?'Chưa có vị trí hiển thị':(d.stale?'GPS cũ · ':'GPS · ')+gpsAge(d.updated,view!.now)}</span>
        {d.orderId&&view?.decisions.some(x=>x.orderId===d.orderId)
          ?<button onClick={()=>explain(d.orderId!)}>{d.code??'Đơn #'+d.orderId} · Xem lý do</button>:d.code}
      </div>)}
    </div>
  </>
}

const roundId = (round:Round) => round.at + '/' + (round.offerId ?? 'none')
function Explain({view,order,setOrder}:{view?:View;order?:number;setOrder:(id?:number)=>void}){
  const [picked,setPicked]=useState<string>()
  const rounds=view?.decisions??[]
  const orders=[...new Set(rounds.map(x=>x.orderId))]
  const selectedOrder=order??orders[0]
  const history=rounds.filter(x=>x.orderId===selectedOrder)
  const round=picked?history.find(r=>roundId(r)===picked):history[0]
  const outcomes=new Map(view?.outcomes.map(o=>[o.id,o]))
  const outcome=round?.offerId!=null?outcomes.get(round.offerId):undefined
  const previous=round?history[history.indexOf(round)+1]:undefined
  const last=previous?.offerId!=null?outcomes.get(previous.offerId):undefined
  return <section className="dispatch-panel">
    <h3>Quyết định gán đơn</h3>
    <p>Hiển thị 20 lượt gần nhất trên toàn hệ thống. Máy chủ giữ tối đa 100 lượt trong bộ nhớ và mất lịch sử khi khởi động lại. Điểm là dữ liệu tại lúc xét, trạng thái lời mời được cập nhật riêng.</p>
    {!rounds.length?<Empty description="Chưa có quyết định trong bộ nhớ"/>:<>
      <div className="dispatch-tools">
        <label>Tìm đơn<Select showSearch optionFilterProp="label" value={selectedOrder} style={{width:180,maxWidth:'100%'}}
          aria-label="Tìm đơn" onChange={id=>{setOrder(id);setPicked(undefined)}}
          options={orders.map(value=>({value,label:'Đơn #'+value}))}/></label>
        <label>Lượt xét<select disabled={!history.length} value={picked??''}
          onChange={e=>{setPicked(e.target.value||undefined);setOrder(selectedOrder)}}>
          <option value="">Mới nhất</option>
          {history.map(r=><option key={roundId(r)} value={roundId(r)}>{time(r.at)} · {r.offerId?'Mời #'+r.offerId:'Không mời'}</option>)}
        </select></label>
      </div>
      {!round?<Alert showIcon type="warning" message="Lượt xét đã ra khỏi 20 lượt gần nhất. Hãy chọn lại đơn hoặc lượt xét."/>:<>
        <div className="dispatch-summary">
          <p>{time(round.at)} · Đơn #{round.orderId}</p>
          <h3>{round.winner!=null?'Mời tài xế #'+round.winner:'Không phát lời mời'}</h3>
          {round.winner!=null && <p>Ứng viên đầu tiên qua kiểm tra lại. {outcome?.status==='ACCEPTED'
            ? 'Tài xế #'+round.winner+' đã nhận đơn.'
            : 'Chưa có xác nhận nhận đơn ở lượt này.'}</p>}
          {last&&(last.status==='EXPIRED'||last.status==='REJECTED')&&
            <p>Lời mời trước #{last.id} · {labels[last.status]}. Xét lại các ứng viên ở lượt này.</p>}
        </div>
        <p>Ưu tiên người chưa được mời, sau đó điểm cao hơn, khoảng cách ngắn hơn và mã tài xế nhỏ hơn. Dưới 10 đơn dùng điểm mặc định cho ba chỉ số ngoài khoảng cách.</p>
        <ScoreTable entries={round.entries}/>
      </>}
      <h3>Lịch sử lời mời</h3>
      {history.map(r=>{
        const o=r.offerId!=null?outcomes.get(r.offerId):undefined
        const at=o?.status==='EXPIRED'?o.expiresAt:o?.respondedAt
        return <button type="button" className="dispatch-timeline" key={roundId(r)} aria-pressed={round===r}
          onClick={()=>{setOrder(selectedOrder);setPicked(roundId(r))}}>
          <span>{time(r.at)}</span><b>{r.offerId?'Lời mời #'+r.offerId+' → Tài xế #'+r.winner:'Không có lời mời'}</b>
          {o?<Tag color={o.status==='ACCEPTED'?'green':'default'}>{labels[o.status]??o.status}{at?' · '+time(at):''}</Tag>:r.offerId?'Chưa có kết quả':null}
        </button>
      })}
    </>}
  </section>
}

function MonitorData({tab,changeTab}:{tab:'live'|'explain';changeTab:(tab:Tab)=>void}){
  const [view,setView]=useState<View>()
  const [lost,setLost]=useState(false)
  const [order,setOrder]=useState<number>()
  useEffect(()=>{
    let disposed=false, pending=false
    let timer:number|undefined, controller:AbortController|undefined
    async function poll(){
      if(disposed||document.hidden||pending)return
      pending=true
      const request=new AbortController()
      controller=request
      try{
        const res=await api.get<View>('/admin/driver-monitoring',{signal:request.signal,timeout:4500})
        if(!disposed&&!request.signal.aborted){setView(res.data);setLost(false)}
      }catch{if(!disposed&&!request.signal.aborted){setLost(true);setView(undefined)}}
      finally{
        pending=false
        if(!disposed&&!document.hidden)timer=window.setTimeout(poll,request.signal.aborted?0:5000)
      }
    }
    function visibility(){clearTimeout(timer);if(document.hidden){controller?.abort();setView(undefined)}else void poll()}
    document.addEventListener('visibilitychange',visibility)
    void poll()
    return ()=>{disposed=true;controller?.abort();clearTimeout(timer);document.removeEventListener('visibilitychange',visibility)}
  },[])
  return <>
    <div role="status">{view?'Cập nhật '+time(view.now)+' · Tự làm mới sau 5 giây':lost?'Chưa có dữ liệu mới':'Đang kết nối…'}</div>
    {lost&&<Alert type="warning" showIcon message="Mất kết nối. Đã ẩn vị trí và đang thử lại."/>}
    {tab==='live'?<Live view={view} explain={id=>{setOrder(id);changeTab('explain')}}/>:
      <Explain view={view} order={order} setOrder={setOrder}/>}
  </>
}

export default function DriverMonitor(){
  const [tab,setTab]=useState<Tab>('live')
  return <section className="dispatch-page">
    <header>
      <h2>Giám sát tài xế</h2>
      <div className="dispatch-tabs" role="group" aria-label="Chế độ giám sát">
        {tabs.map(t=><button key={t.id} aria-pressed={t.id===tab} onClick={()=>setTab(t.id)}>{t.name}</button>)}
      </div>
    </header>
    {tab==='lab'?<>
      <div className="dispatch-warning" role="status"><b>MÔ PHỎNG</b> · Thử quy tắc gán đơn trên dữ liệu giả lập. Không gửi lời mời hoặc thay đổi hệ thống thật.</div>
      <DispatchLab/>
    </>:<MonitorData tab={tab} changeTab={setTab}/>}
  </section>
}
