import { Link } from 'react-router-dom'
import { ClockCircleOutlined, EnvironmentOutlined, RightOutlined, StarFilled } from '@ant-design/icons'
import type { RestaurantSummaryDTO } from '../../api/restaurants'
import { restaurantArt } from './catalogArt'

export default function RestaurantCard({ restaurant: r }: { restaurant: RestaurantSummaryDTO }) {
  const open = r.openStatus === 'OPEN'
  const { front } = restaurantArt(r.logoUrl)
  return <Link to={'/restaurants/' + r.id} className="fe-restaurant fe-card">
    <span className="fe-photo">
      <img key={front} src={front}
        onError={e => { e.currentTarget.hidden = true }}
        onLoad={e => { e.currentTarget.hidden = false }}
        alt="" className={open ? '' : 'opacity-50'} />
      <span className={'fe-status' + (open ? ' is-open' : '')}>
        {open ? 'Đang mở' : r.openStatus === 'TEMP_CLOSED' ? 'Tạm đóng cửa' : 'Quán đóng cửa'}
      </span>
    </span>
    <div className="fe-info-shop">
      <div className="fe-shop-title">
        {r.logoUrl && <img key={r.logoUrl} src={r.logoUrl}
          onError={e => { e.currentTarget.hidden = true }}
          onLoad={e => { e.currentTarget.hidden = false }}
          alt="" />}
        <div><h3>{r.name}</h3><p>{r.cuisineName}</p></div>
      </div>
      <div className="fe-stats">
        {r.ratingCount > 0
          ? <span><StarFilled className="text-amber-500" /> {r.avgRating.toFixed(1)} ({r.ratingCount})</span>
          : <span>Chưa có đánh giá</span>}
        {r.prepTimeMinutes > 0 && <span><ClockCircleOutlined /> Chuẩn bị {r.prepTimeMinutes} phút</span>}
      </div>
      <p className="fe-address" title={r.address}><EnvironmentOutlined /> {r.address}</p>
      <div className="fe-shop-foot">
        {r.distanceKm != null ? <span>{r.distanceKm.toLocaleString('vi-VN')} km đường chim bay</span> :
          <span>Tối thiểu {r.minOrderAmount.toLocaleString('vi-VN')}đ</span>}
        <strong>Xem quán <RightOutlined /></strong>
      </div>
    </div>
  </Link>
}
