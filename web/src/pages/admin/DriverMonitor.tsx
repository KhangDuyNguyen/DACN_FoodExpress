import {displayTime as time, gpsAge} from './monitorTime'
import "./DriverPins.css"
import { useLayoutEffect, useEffect, useRef, useState } from 'react'
import { Alert, Card, Empty, Select, Tag, Typography } from 'antd'
import { api } from '../../api/client'
import type { Map as StreetMap, Marker } from '@vietmap/vietmap-gl-js'

type Driver = { id:number; online:boolean; state:string; stale:boolean; lat:number|null; lng:number|null; updated:string|null; orderId:number|null; code:string|null }
type Entry = { driverId:number; reason:string; invited:boolean; rank:number|null; km:number|null; total:number|null; neutral:boolean; points:{distance:number;completion:number;acceptance:number;rating:number}|null }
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
   setHover(id=>valid.some(d=>d.id===id)?id:undefined)
   pins.current.forEach((pin,id)=>{if(!valid.some(d=>d.id===id)){pin.remove();pins.current.delete(id)}})
   sdk().then(({default:gl})=>{
     if(cancelled)return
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
 </div><button disabled={!map} onClick={()=>{fitted.current=false;requestFit(n=>n+1)}}>Xem tất cả vị trí</button></>
}

export default function DriverMonitor(){
 const [view,setView]=useState<View>()
 const [lost,setLost]=useState(false)
 const [filter,setFilter]=useState('ALL')
 const [selected,select]=useState<number>()
 const [focus,setFocus]=useState<Focus>()
 const [order,setOrder]=useState<number>()
 useEffect(()=>{
   let disposed=false, pending=false
   let timer:number|undefined, controller:AbortController|undefined
   async function poll(){
     if(disposed||document.hidden||pending)return
     pending=true
     controller=new AbortController()
     try{
       const res=await api.get<View>('/admin/driver-monitoring',{signal:controller.signal,timeout:4500})
       if(!disposed&&!controller.signal.aborted){setView(res.data);setLost(false)
         select(id=>res.data.drivers.some(d=>d.id===id)?id:undefined)}
     }catch{if(!disposed&&!controller.signal.aborted){setLost(true);setView(undefined);select(undefined)}}
     finally{pending=false;if(!disposed&&!document.hidden)timer=window.setTimeout(poll,5000)}
   }
   function visibility(){clearTimeout(timer);if(document.hidden){controller?.abort();setView(undefined)}else void poll()}
   document.addEventListener('visibilitychange',visibility)
   void poll()
   return ()=>{disposed=true;controller?.abort();clearTimeout(timer);document.removeEventListener('visibilitychange',visibility)}
 },[])
 const all=view?.drivers??[]
 const filters=[['ALL','Tất cả'],['ONLINE','Trực tuyến'],...['READY','OFFER','BUSY','GPS'].map(k=>[k,labels[k]])]
 const match=(d:Driver,k:string)=>k==='ALL'||(k==='ONLINE'?d.online:k==='GPS'?d.stale:k===d.state)
 const drivers=all.filter(d=>match(d,filter))
 const current=drivers.find(d=>d.id===selected)
 const rounds=view?.decisions??[]
 const selectedOrder=rounds.some(x=>x.orderId===order)?order:rounds[0]?.orderId
 const history=rounds.filter(x=>x.orderId===selectedOrder)
 function transition(i:number){
   const previous=history[i+1]
   if(!previous?.offerId)return null
   const status=view?.outcomes.find(o=>o.id===previous.offerId)?.status
   if(status!=='EXPIRED' && status!=='REJECTED')return null
   return <p>Lời mời trước #{previous.offerId} · {labels[status]}. Xét lại các ứng viên ở lượt này.</p>
 }
 function outcome(round:Round){
   const result=view?.outcomes.find(o=>o.id===round.offerId)
   if(!result)return null
   const at=result.status==='EXPIRED'?result.expiresAt:result.respondedAt
   return <Tag style={{marginLeft:8}}>{labels[result.status]??result.status}{at?' · '+time(at):''}</Tag>
 }
 return <section style={{display:'grid',gridTemplateColumns:'minmax(0,1fr)',gap:16}}>
   <header><Typography.Title level={3}>Giám sát tài xế</Typography.Title>
   <Typography.Text type="secondary">{view?'Cập nhật '+time(view.now)+' · Tự làm mới sau 5 giây':lost?'Chưa có dữ liệu mới':'Đang kết nối…'}</Typography.Text></header>
   {lost&&<Alert type="warning" showIcon message="Mất kết nối. Đã ẩn vị trí và đang thử lại."/>}
   <div style={{display:'grid',gridTemplateColumns:'repeat(auto-fit,minmax(140px,1fr))',gap:12}}>
   {filters.slice(1).map(([k,label])=><Card key={k} size="small"><span>{label}</span><div style={{color:colors[k]??'#475569',fontSize:28,fontWeight:700}}>{view?all.filter(d=>match(d,k)).length:'—'}</div></Card>)}</div>
   <ul className="fe-driver-legend" aria-label="Chú thích màu tài xế">
     {['READY','OFFER','BUSY','GPS'].map(k=><li key={k}><i style={{background:colors[k]??'#64748b'}}/>{labels[k]}</li>)}
   </ul>
   <FleetMap selected={selected} now={view?.now??''} focus={focus} drivers={drivers} select={select}/>
   {current&&(!key||!located(current))&&<Alert type="info" message={'Tài xế #'+current.id+' · '+labels[current.state]+(current.stale?' · GPS cũ hoặc thiếu':'')+' · GPS '+time(current.updated)+' · '+(current.code??'Không có đơn')}/>}
   <Card title="Danh sách tài xế">
   <Select aria-label="Lọc tài xế" value={filter} style={{width:220,maxWidth:"100%"}} onChange={k=>{setFilter(k);select(undefined)}} options={filters.map(([value,label])=>({value,label}))}/>
   {!drivers.length&&<Empty description={view?'Không có tài xế phù hợp':'Chưa có dữ liệu'}/>}
   {drivers.map(d=><div key={d.id} style={{padding:'12px 0',borderBottom:'1px solid #eee',display:'flex',gap:12,flexWrap:'wrap'}}>
     <button onClick={()=>{select(d.id);setFocus(located(d)?{lat:d.lat!,lng:d.lng!}:undefined)}}>Tài xế #{d.id}</button>
     <Tag color={color(d)}>{labels[d.state]}</Tag>{!d.online&&'Ngoại tuyến'}{d.stale&&d.state!=='GPS'&&'GPS cũ hoặc thiếu'}
     <span>GPS {time(d.updated)}</span>
     {d.orderId&&rounds.some(x=>x.orderId===d.orderId)?<a href="#decisions" onClick={()=>setOrder(d.orderId!)}>{d.code} · Xem lý do</a>:d.code}
   </div>)}</Card>
   <Card id="decisions" title="Quyết định gán đơn">
   {!rounds.length?<Empty description="Chưa có quyết định trong bộ nhớ"/>:<>
   <Select style={{width:210}} value={selectedOrder} onChange={setOrder} options={[...new Set(rounds.map(x=>x.orderId))].map(value=>({value,label:'Đơn #'+value}))}/>
   <p>Ưu tiên người chưa được mời, sau đó điểm cao hơn, khoảng cách ngắn hơn và mã tài xế nhỏ hơn.</p>
   {history.map((x,i)=><div key={i} style={{marginTop:18}}><strong>{time(x.at)} · {x.winner?'Mời tài xế #'+x.winner:'Không phát lời mời'}</strong>{outcome(x)}{transition(i)}
   {x.entries.some(e=>e.driverId===x.winner && e.reason==='SELECTED')&&<p>Ứng viên đầu tiên qua kiểm tra lại theo thứ tự ưu tiên của lượt này.</p>}
   {x.entries.map(e=><p key={e.driverId}>{e.rank?'Hạng '+e.rank+' · ':''}Tài xế #{e.driverId} · {e.points?'Đủ điều kiện khi chấm điểm':'Không được chấm điểm'} · {labels[e.reason]??e.reason} · {e.invited?'Đã mời':'Chưa mời'}
   {e.points&&<> · {e.km?.toFixed(3)} km · {e.total?.toFixed(2)} điểm (gần {e.points.distance.toFixed(2)}, hoàn thành {e.points.completion}, nhận {e.points.acceptance.toFixed(2)}, sao {e.points.rating.toFixed(2)}) · {e.neutral?'Dưới 10 đơn, điểm mặc định':'Đủ lịch sử giao'}</>}</p>)}</div>)}</>}
   </Card>
 </section>
}
