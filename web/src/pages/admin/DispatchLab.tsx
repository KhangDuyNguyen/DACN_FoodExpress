import { useRef, useState } from 'react'
import type { PointerEvent } from 'react'
import { newDriver, scenarios, simulate, production, weightKeys, validWeights } from './dispatchSimulation'
import type { Driver, Point, Scene, Weights } from './dispatchSimulation'
import { ScoreTable } from './ScoreTable'

type Selection = 'restaurant' | 'destination' | number
const labels = { distance:'Gần quán', completion:'Hoàn thành', acceptance:'Nhận đơn', rating:'Đánh giá' }
const pinName = (id: Selection) => typeof id==='number' ? 'Tài xế #'+id : id==='restaurant'?'Quán':'Điểm giao'
const clamp = (n:number, min:number, max:number) => Math.min(max,Math.max(min,n))
const round = (n:number) => Math.round(n*1e6)/1e6
const project = (p:Point) => ({x:round((p.lng-106.7)*7000+300), y:round((10.8-p.lat)*7000+180)})
const invert = (x:number,y:number) => ({
  lat:round(10.8+(180-clamp(y,23,337))/7000),
  lng:round(106.7+(clamp(x,23,577)-300)/7000),
})

function Diagram({scene,selected,select,move}:{
  scene:Scene;selected:Selection;select:(id:Selection)=>void;move:(id:Selection,p:Point)=>void
}) {
  const drag=useRef<{id:Selection;pointer:number}|undefined>(undefined)
  function pointer(event:PointerEvent<SVGSVGElement>) {
    const active=drag.current
    if(!active || event.pointerId!==active.pointer)return
    const svg=event.currentTarget
    const matrix=svg.getScreenCTM()
    if(!matrix)return
    const point=new DOMPoint(event.clientX,event.clientY).matrixTransform(matrix.inverse())
    move(active.id,invert(point.x,point.y))
  }
  const points:{id:Selection;point:Point;text:string;color:string}[]=[
    {id:'restaurant',point:scene.restaurant,text:'Q',color:'#ea580c'},
    {id:'destination',point:scene.destination,text:'G',color:'#6d28d9'},
    ...scene.drivers.filter(d=>d.gpsAge!==null).map(d=>({
      id:d.id,point:d,text:String(d.id),color:d.gpsAge!>60||d.gpsAge!<0?'#64748b':'#0369a1',
    })),
  ]
  return <svg viewBox="0 0 600 360" className="dispatch-board" role="group" aria-label="Sơ đồ mô phỏng, kéo điểm hoặc dùng phím mũi tên"
    onPointerMove={pointer} onPointerUp={()=>{drag.current=undefined}}
    onPointerCancel={()=>{drag.current=undefined}} onLostPointerCapture={()=>{drag.current=undefined}}>
    <defs>
      <pattern id="dispatch-grid" width="50" height="50" patternUnits="userSpaceOnUse">
        <path d="M50 0H0V50" fill="none" stroke="#cbd9e7"/>
      </pattern>
    </defs>
    <rect width="600" height="360" fill="url(#dispatch-grid)"/>
    <circle cx={project(scene.restaurant).x} cy={project(scene.restaurant).y} r="90" fill="#fdba741a" stroke="#f97316" strokeDasharray="5 6"/>
    {points.sort((a,b)=>Number(a.id===selected)-Number(b.id===selected)).map(({id,point,text,color})=>{
      const {x,y}=project(point)
      return <g key={id} transform={`translate(${x} ${y})`} role="button" tabIndex={0} aria-pressed={id===selected}
        aria-label={pinName(id)} style={{touchAction:'none',cursor:'grab'}}
        onPointerDown={event=>{
          if(!event.isPrimary || event.button!==0)return
          event.currentTarget.ownerSVGElement?.setPointerCapture(event.pointerId)
          drag.current={id,pointer:event.pointerId}
          select(id)
        }}
        onKeyDown={event=>{
          const step=event.shiftKey?20:4
          const offsets:Record<string,[number,number]>={ArrowLeft:[-step,0],ArrowRight:[step,0],ArrowUp:[0,-step],ArrowDown:[0,step]}
          const delta=offsets[event.key]
          if(delta || event.key==='Enter'||event.key===' '){
            event.preventDefault()
            select(id)
            if(delta)move(id,invert(x+delta[0],y+delta[1]))
          }
        }}>
        {selected===id&&<circle r="22" stroke="#172554" fill="#fff" strokeWidth="2"/>}
        <circle r="18" fill={color} stroke="#fff" strokeWidth="2"/>
        <text textAnchor="middle" y="6" fontSize="17" fontWeight="700" fill="white">{text}</text>
      </g>
    })}
  </svg>
}

function Numeric({label,value,onChange,min=0,max=99999,step=1}:{
  label:string;value:number;onChange:(n:number)=>void;min?:number;max?:number;step?:number
}) {
  return <label>{label}<input type="number" value={value} min={min} max={max} step={step}
    onFocus={e=>e.target.select()}
    onChange={e=>onChange(round(clamp(Math.round(Number(e.target.value)/step)*step,min,max)))}/></label>
}

function DriverControls({d,patch}:{d:Driver;patch:(part:Partial<Driver>)=>void}){
  const flags = [
    ['online','Trực tuyến'],['active','Tài khoản ACTIVE'],['driverRole','Vai trò DRIVER'],['approved','Đã duyệt'],
    ['busy','Đang giao'],['pending','Chờ phản hồi'],['recheckFails','Trượt kiểm tra lại'],
  ] as const
  return <>
    <div className="dispatch-flags">
      {flags.map(([k,label])=><label key={k}><input type="checkbox" checked={d[k]} onChange={()=>patch({[k]:!d[k]})}/>{label}</label>)}
      <label><input type="checkbox" checked={d.gpsAge===null} onChange={()=>patch({gpsAge:d.gpsAge===null?5:null})}/>Thiếu GPS</label>
      <label><input type="checkbox" checked={d.rating===null} onChange={()=>patch({rating:d.rating===null?4.5:null})}/>Chưa có sao</label>
    </div>
    <div className="dispatch-fields">
      {d.gpsAge!==null&&<Numeric label="Tuổi GPS (giây)" value={d.gpsAge} min={-60} onChange={gpsAge=>patch({gpsAge})}/>}
      <Numeric label="Đã giao" value={d.delivered} onChange={delivered=>patch({delivered})}/>
      <Numeric label="Đã nhận" value={d.accepted} onChange={accepted=>patch({accepted})}/>
      <Numeric label="Từ chối" value={d.rejected} onChange={rejected=>patch({rejected})}/>
      {d.rating!==null&&<Numeric label="Số sao" value={d.rating} min={1} max={5} step={0.1} onChange={rating=>patch({rating})}/>}
      <label>Lời mời đơn này<select value={d.invitation} onChange={e=>patch({invitation:e.target.value as Driver['invitation']})}>
        <option value="never">Chưa mời</option><option value="rejected">Từ chối</option>
        <option value="expired">Hết hạn</option><option value="unknownExpiry">Thiếu mốc hết hạn</option>
      </select></label>
      {d.invitation==='expired'&&<Numeric label="Đã hết hạn (giây)" value={d.expiredAgo} onChange={expiredAgo=>patch({expiredAgo})}/>}
    </div>
  </>
}

export default function DispatchLab(){
  const [index,setIndex]=useState(0)
  const [scene,setScene]=useState<Scene>(scenarios[0].scene)
  const [weights,setWeights]=useState<Weights>(production)
  const [selected,select]=useState<Selection>(1)
  const [mode,setMode]=useState<'nearest'|'production'|'custom'>('production')
  const driver=scene.drivers.find(d=>d.id===selected)
  const point=typeof selected==='number'?driver:scene[selected]
  function reset(next:number){
    setIndex(next)
    setScene(scenarios[next].scene)
    select(1)
    setMode('production')
    setWeights(production)
  }
  function patch(id:number,part:Partial<Driver>){
    setScene(s=>({...s,drivers:s.drivers.map(d=>d.id===id?{...d,...part}:d)}))
  }
  function move(id:Selection,p:Point){
    if(typeof id==='number')patch(id,p)
    else setScene(s=>({...s,[id]:p}))
  }
  function add(){
    const id=Math.max(0,...scene.drivers.map(d=>d.id))+1
    const d=newDriver(id,invert(80+((id-1)%6)*82,50+(Math.floor((id-1)/6)%4)*82))
    setScene({...scene,drivers:[...scene.drivers,d]})
    select(id)
  }
  const modes = [
    {id:'nearest',name:'Gần nhất',result:simulate(scene,'nearest')},
    {id:'production',name:'Chấm điểm V2',result:simulate(scene)},
    {id:'custom',name:'Trọng số tùy chỉnh',result:validWeights(weights)?simulate(scene,weights):null},
  ] as const
  const result=modes.find(m=>m.id===mode)?.result
  return <section className="dispatch-lab">
    <div className="dispatch-panel">
      <div className="dispatch-tools">
        <label>Kịch bản<select value={index} onChange={e=>reset(Number(e.target.value))}>
          {scenarios.map((s,i)=><option key={s.name} value={i}>{i+1}. {s.name}</option>)}
        </select></label>
        <label>Đơn mô phỏng<select value={scene.status} onChange={e=>setScene({...scene,status:e.target.value as Scene['status']})}>
          <option value="PLACED">Mới đặt</option><option value="PREPARING">Đang chuẩn bị</option>
          <option value="READY_FOR_PICKUP">Chờ lấy</option><option value="CANCELLED">Đã hủy</option>
        </select></label>
        <button className="dispatch-button" onClick={()=>reset(index)}>Đặt lại kịch bản</button>
      </div>
      <div className="dispatch-columns">
        <div>
          <Diagram scene={scene} selected={selected} select={select} move={move}/>
          <p><b style={{color:'#c2410c'}}>Q · Quán</b>　<b style={{color:'#6d28d9'}}>G · Điểm giao</b>　<b>Số · Tài xế</b></p>
          <p>Kéo điểm hoặc dùng phím mũi tên. Chỉ tính khoảng cách từ tài xế tới quán. GPS cũ màu xám, thiếu GPS không tạo điểm.</p>
        </div>
        <div>
          <div className="dispatch-tools">
            <label>Đang chỉnh<select value={selected} onChange={e=>select(e.target.value==='restaurant'||e.target.value==='destination'?e.target.value:Number(e.target.value))}>
              <option value="restaurant">Quán</option><option value="destination">Điểm giao</option>
              {scene.drivers.map(d=><option key={d.id} value={d.id}>{pinName(d.id)}</option>)}
            </select></label>
            <button className="dispatch-button primary" onClick={add}>+ Tài xế</button>
            {driver&&<button className="dispatch-button" onClick={()=>{
              const drivers=scene.drivers.filter(d=>d.id!==driver.id)
              setScene({...scene,drivers})
              select(drivers[0]?.id??'restaurant')
            }}>Xóa #{driver.id}</button>}
          </div>
          {point&&driver?.gpsAge!==null&&<p>{pinName(selected)} · {point.lat.toFixed(6)}, {point.lng.toFixed(6)}</p>}
          {driver&&<DriverControls d={driver} patch={p=>patch(driver.id,p)}/>}
        </div>
      </div>
    </div>
    <div className="dispatch-panel">
      <h3>So sánh phương án</h3>
      <p>Giữ thứ tự ưu tiên người chưa được mời. Xếp hạng theo điểm giảm dần, khoảng cách tăng dần rồi mã tăng dần. Phương án gần nhất bỏ qua điểm.</p>
      <div className="dispatch-tools">
        {weightKeys.map(k=><Numeric key={k} label={labels[k]} value={weights[k]} max={100}
          onChange={v=>{setWeights({...weights,[k]:v});setMode('custom')}}/>)}
        <button className="dispatch-button" onClick={()=>setWeights(production)}>Khôi phục 50/20/20/10</button>
      </div>
      {!validWeights(weights)&&<p role="alert">Tổng trọng số hiện là {Object.values(weights).reduce((a,b)=>a+b)}. Cần đúng 100 để chạy tùy chỉnh.</p>}
      <div className="dispatch-choice">
        {modes.map(m=><button key={m.id} onClick={()=>setMode(m.id)} aria-pressed={m.id===mode} disabled={!m.result}>
          {m.name}<b>{!m.result?'Sai trọng số':!m.result.assignable?'Đơn không hợp lệ':m.result.winner===null?'Không mời':'Mời #'+m.result.winner}</b>
        </button>)}
      </div>
      {result?.assignable && <ScoreTable entries={result.entries} nearest={mode==='nearest'}/>}
      {result&&!result.assignable&&<p>Trạng thái đơn không cho phép gán tài xế.</p>}
      <details className="dispatch-exclusions">
        <summary>Quy tắc tính điểm và mời lại</summary>
        <p>Điểm gần quán = trọng số / (1 + km / 5). Từ 10 đơn đã giao, điểm hoàn thành bằng trọng số. Tỷ lệ nhận = đã nhận / (đã nhận + từ chối). Điểm sao theo trung bình trên 5.</p>
        <p>Dưới 10 đơn, ba tiêu chí ngoài khoảng cách nhận 80% trọng số. Khi đủ lịch sử nhưng thiếu mẫu nhận hoặc sao, dùng 80% riêng cho tiêu chí thiếu.</p>
        <p>GPS hợp lệ từ 0 đến 60 giây. Lời mời kéo dài 30 giây. Khi đã hết hạn, chờ thêm 60 giây mới có thể mời lại. Đã từ chối sẽ bị loại khỏi đơn này.</p>
      </details>
    </div>
  </section>
}
