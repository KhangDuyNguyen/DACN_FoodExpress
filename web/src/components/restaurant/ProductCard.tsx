import { Link } from 'react-router-dom'
import { ShopOutlined, PlusOutlined } from '@ant-design/icons'
import type { MenuItemDTO, RestaurantSummaryDTO } from '../../api/restaurants'

type Dish = Pick<MenuItemDTO, 'name' | 'description' | 'imageUrl' | 'isAvailable' | 'price'> & {
  restaurantId: number
  restaurantName: string
  restaurantOpenStatus: RestaurantSummaryDTO['openStatus']
  reason?: string
}

export default function ProductCard({ item, open }: { item: Dish; open: () => void }) {
  const status = item.restaurantOpenStatus
  const blocked = status !== 'OPEN' ? (status === 'TEMP_CLOSED' ? 'Tạm đóng cửa' : 'Quán đóng cửa') :
    !item.isAvailable ? 'Hết hàng' : null
  return <article className="fe-dish fe-card">
    <button className="fe-dish-title" onClick={open}>
      <span className="fe-photo">
        {item.imageUrl && <img key={item.imageUrl} src={item.imageUrl}
          onError={e => { e.currentTarget.hidden = true }}
          onLoad={e => { e.currentTarget.hidden = false }}
          loading="lazy" className={blocked ? 'opacity-50' : ''} alt="" />}
        {blocked && <span className="fe-status">{blocked}</span>}
      </span>
      <strong>{item.name}</strong>
    </button>
    <Link className="fe-shop" to={'/restaurants/' + item.restaurantId}><ShopOutlined /> {item.restaurantName}</Link>
    {item.description && <p className="fe-description">{item.description}</p>}
    {item.reason && <details className="fe-reason">
      <summary>Vì sao gợi ý?</summary>
      <p>{item.reason}</p>
    </details>}
    <div className="fe-price"><b>{item.price.toLocaleString('vi-VN')}đ</b>
      <button className="fe-primary" onClick={open} disabled={!!blocked} aria-label={'Thêm ' + item.name}><PlusOutlined /> Thêm</button>
    </div>
  </article>
}
