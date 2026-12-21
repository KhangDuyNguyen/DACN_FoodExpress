import { reasons } from './dispatchSimulation'
import type { Entry } from './dispatchSimulation'

export function ScoreTable({entries, nearest=false}: {entries:Entry[];nearest?:boolean}) {
  const excluded = entries.filter(e=>e.rank == null)
  const ranked = entries.filter(e=>e.rank != null)
  return <>
    {ranked.length > 0 ? <div className="dispatch-scroll" role="region" aria-label="Bảng điểm ứng viên" tabIndex={0}>
      <table>
        <thead><tr>
          <th>Hạng</th><th>Tài xế</th><th>Km</th>
          {!nearest && <><th>Gần quán</th><th>Hoàn thành</th><th>Nhận đơn</th><th>Đánh giá</th><th>Tổng</th></>}
          <th>Kiểm tra lại</th>
        </tr></thead>
        <tbody>{ranked.map(({driverId, rank, invited, points, total, km, neutral, reason}) =>
          <tr key={driverId} data-reason={reason}>
            <td data-label="Hạng">{rank}</td><th data-label="Tài xế">#{driverId}<small>{invited?'Đã mời trước':'Chưa mời trước'}</small></th>
            <td data-label="Km">{km?.toFixed(3)}</td>
            {!nearest && <><td data-label="Gần quán">{points?.distance.toFixed(2)}</td><td data-label="Hoàn thành">{points?.completion.toFixed(2)}</td>
              <td data-label="Nhận đơn">{points?.acceptance.toFixed(2)}</td><td data-label="Đánh giá">{points?.rating.toFixed(2)}</td>
              <td data-label="Tổng điểm"><b>{total?.toFixed(2)}</b>{neutral&&<small>Dưới 10 đơn</small>}</td></>}
            <td data-label="Kiểm tra lại">{reasons[reason] ?? reason}</td>
          </tr>)}</tbody>
      </table>
    </div> : <p>Không có tài xế đủ điều kiện để xếp hạng.</p>}
    {excluded.length>0 && <details className="dispatch-exclusions" open>
      <summary>Không đủ điều kiện ({excluded.length})</summary>
      {excluded.map(e=><p key={e.driverId}><b>#{e.driverId}</b> · {reasons[e.reason] ?? e.reason}
        {e.invited?' · Đã mời trước':''}</p>)}
    </details>}
  </>
}
