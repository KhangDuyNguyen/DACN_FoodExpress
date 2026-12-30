import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { z } from 'zod'
import {
  addressesQueryKey,
  createAddress,
  reverseAddress,
  resolvePlace,
  searchPlaces,
  type Place,
  deleteAddress,
  fetchMyAddresses,
  setDefaultAddress,
  updateAddress,
  type Address,
  type AddressBody,
} from '../../api/addresses'
import { tabSession } from '../../api/client'
import { currentPositionCallbacks } from './currentPositionCallbacks'
import { getApiError } from '../../api/apiError'
import { safeRedirect } from '../../auth/homePath'
import { useAuth } from '../../auth/useAuth'
import LocationPicker, { type LatLng } from '../../components/map/LocationPicker'

// Quy tac giong backend (AddressRequest.java). Toa do lay tu ban do nen kiem tra rieng.
const schema = z.object({
  label: z.string().trim().max(50, 'Tên gợi nhớ tối đa 50 ký tự'),
  receiverName: z.string().trim().min(1, 'Vui lòng nhập tên người nhận').max(100, 'Tên người nhận tối đa 100 ký tự'),
  receiverPhone: z.string().trim().regex(/^0\d{9}$/, 'Số điện thoại phải gồm 10 chữ số, bắt đầu bằng 0'),
  addressLine: z.string().trim().min(1, 'Vui lòng nhập địa chỉ').max(255, 'Địa chỉ tối đa 255 ký tự'),
  isDefault: z.boolean(),
})

type FormValues = z.infer<typeof schema>

const fieldClass = 'mt-1 w-full rounded border px-3 py-2 focus:border-green-500 focus:outline-none'

function readDraft(owner: number | undefined) {
  try {
    const draft = JSON.parse(sessionStorage.getItem('addressDraft') || 'null')
    if (owner === undefined || draft?.owner !== owner || !(draft.until > Date.now())) return null
    const form = z.object({
      label: z.string(), receiverName: z.string(), receiverPhone: z.string(),
      addressLine: z.string(), isDefault: z.boolean(),
    }).parse(draft.form)
    const point = z.object({ lat: z.number().min(-90).max(90), lng: z.number().min(-180).max(180) })
      .nullable().parse(draft.point)
    const id = z.union([z.literal('new'), z.number().int().positive()]).parse(draft.id)
    return { form, point, id }
  } catch { return null }
}

export default function Addresses() {
  const { user, token } = useAuth()
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  // Vao tu trang thanh toan (?redirect=/checkout) thi luu xong quay lai do
  const redirect = safeRedirect(searchParams.get('redirect'))
  const queryClient = useQueryClient()
  const { data: addresses = [], isLoading } = useQuery({ queryKey: addressesQueryKey, queryFn: fetchMyAddresses })

  // null = dang dong form, 'new' = them dia chi moi, so = id dia chi dang sua
  const [draft] = useState(() => readDraft(user?.id))
  const [editing, setEditing] = useState<number | 'new' | null>(draft?.id ?? null)
  const [point, setPoint] = useState<LatLng | null>(draft?.point ?? null)
  const [pointError, setPointError] = useState<string | null>(null)

  const {
    register,
    getValues,
    setValue,
    handleSubmit,
    reset,
    setError,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: draft?.form ?? { label: '', receiverName: '', receiverPhone: '', addressLine: '', isDefault: false },
  })

  const [hits, setHits] = useState<Place[]>([])
  const [confirmed, setConfirmed] = useState(false)
  const [locating, setLocating] = useState(false)
  const [resolving, setResolving] = useState(false)
  const [revision, setRevision] = useState(0)
  const [hint, setHint] = useState('')
  const lookup = useRef<AbortController | null>(null)
  useEffect(() => () => lookup.current?.abort(), [editing, token])

  // A short-lived, same-tab draft survives reload. Never persist search responses.
  useEffect(() => {
    try { sessionStorage.removeItem('addressDraft') } catch { /* Storage may be disabled. */ }
  }, [])

  useEffect(() => {
    const persist = () => {
      if (!user || editing === null || !token || localStorage.getItem('token') !== token) return
      try {
        sessionStorage.setItem('addressDraft', JSON.stringify({
          owner: user.id, until: Date.now() + 900000, id: editing, form: getValues(), point,
        }))
      } catch { /* Keep the live form usable without storage. */ }
    }
    window.addEventListener('pagehide', persist)
    return () => window.removeEventListener('pagehide', persist)
  }, [editing, user, token, point, getValues])

  function cancelLookup(cancelGps = true) {
    if (cancelGps) {
      setRevision(v => v + 1)
      setLocating(false)
    }
    setHits([])
    setPointError(null)
    setConfirmed(false)
    setResolving(false)
    lookup.current?.abort()
    lookup.current = null
    setHint('')
  }

  function failure(error: unknown) {
    return (error as { response?: { status?: number } })?.response?.status === 429
      ? 'Đã đạt giới hạn tra cứu. Hãy nhập địa chỉ và chọn ghim.'
      : 'Không tra được địa chỉ. Hãy nhập thủ công và chọn ghim.'
  }

  function search(value: string) {
    // If no address entered, auto-locate instead
    if (!value || value.trim().length === 0) {
      autoLocateCurrentPosition()
      return
    }
    
    cancelLookup()
    if (value.trim().length < 3 || value.trim().length > 160) {
      setHint('Nhập từ 3 đến 160 ký tự để tìm trên bản đồ.')
      return
    }
    setResolving(true)
    setHint('Đang tìm địa điểm…')
    const controller = new AbortController()
    lookup.current = controller
    const timer = setTimeout(async () => {
      try {
        const results = await searchPlaces(value.trim(), point, controller.signal)
        if (controller.signal.aborted) return
        if (results.length === 1) {
          void selectPlace(results[0])
          return
        }
        setHits(results)
        setHint(results.length ? 'Chọn địa điểm phù hợp.' : 'Không tìm thấy. Thử tên đường hoặc chọn trên bản đồ.')
      } catch (error) {
        if (!controller.signal.aborted) setHint(failure(error))
      } finally {
        if (lookup.current === controller) setResolving(false)
      }
    }, 600)
    controller.signal.addEventListener('abort', () => clearTimeout(timer), { once: true })
  }

  async function selectPlace(hit: Place) {
    cancelLookup()
    const controller = new AbortController()
    lookup.current = controller
    setResolving(true)
    setHint('Đang xác định vị trí…')
    try {
      const pin = await resolvePlace(hit.refId, controller.signal)
      if (controller.signal.aborted) return
      setConfirmed(false)
      setValue('addressLine', pin.addressLine, { shouldValidate: true, shouldDirty: true })
      setPoint({ lat: pin.lat, lng: pin.lng })
      setPointError(null)
      setHint('Kiểm tra số nhà và chạm bản đồ để điều chỉnh ghim nếu cần.')
    } catch (error) {
      if (!controller.signal.aborted) setHint(failure(error))
    } finally {
      if (lookup.current === controller) setResolving(false)
    }
  }

  function pickPoint(p: LatLng) {
    cancelLookup()
    setPoint(p)
    setPointError(null)
    const controller = new AbortController()
    lookup.current = controller
    setResolving(true)
    setHint('Đang tìm địa chỉ…')
    const timer = setTimeout(async () => {
      try {
        const line = await reverseAddress(p, controller.signal)
        if (controller.signal.aborted) return
        if (line && line.length <= 255) {
          setConfirmed(false)
          setValue('addressLine', line, { shouldValidate: true, shouldDirty: true })
          setHint('Hãy kiểm tra lại số nhà và địa chỉ.')
          return
        }
      } catch (error) {
        if (!controller.signal.aborted) setHint(failure(error))
        return
      } finally {
        if (lookup.current === controller) setResolving(false)
      }
      if (!controller.signal.aborted) setHint('Đã chọn vị trí. Hãy nhập địa chỉ thủ công.')
    }, 600)
    controller.signal.addEventListener('abort', () => clearTimeout(timer), { once: true })
  }


  // Auto-locate and reverse geocode for current location
  function autoLocateCurrentPosition() {
    if (!window.isSecureContext) {
      setHint('Cần HTTPS hoặc localhost để lấy vị trí.')
      return
    }
    if (!navigator.geolocation) {
      setHint('Trình duyệt không hỗ trợ vị trí.')
      return
    }
    
    cancelLookup()
    setLocating(true)
    setHint('Đang lấy vị trí hiện tại…')
    
    const controller = new AbortController()
    lookup.current = controller
    const callbacks = currentPositionCallbacks(
      controller.signal,
      () => !!token && tabSession.owns('Bearer ' + token),
      (position) => {
        const { latitude: lat, longitude: lng } = position.coords
        setLocating(false)
        pickPoint({ lat, lng })
      },
      (error) => {
        setLocating(false)
        setHint(
          error.code === 1 ? 'Bạn chưa cấp quyền vị trí.' :
          error.code === 2 ? 'Thiết bị chưa xác định được vị trí.' : 
          'Lấy vị trí quá thời gian.'
        )
      },
    )
    navigator.geolocation.getCurrentPosition(callbacks.success, callbacks.failure, {
      enableHighAccuracy: true, timeout: 10000, maximumAge: 0,
    })
  }

  function openNew() {
    cancelLookup()
    reset({
      label: '',
      receiverName: user?.fullName ?? '',
      receiverPhone: user?.phone ?? '',
      addressLine: '',
      isDefault: addresses.length === 0,
    })
    setPoint(null)
    setPointError(null)
    setEditing('new')
  }

  function openEdit(address: Address) {
    cancelLookup()
    reset({
      label: address.label ?? '',
      receiverName: address.receiverName,
      receiverPhone: address.receiverPhone,
      addressLine: address.addressLine,
      isDefault: address.isDefault,
    })
    setPoint({ lat: address.lat, lng: address.lng })
    setPointError(null)
    setEditing(address.id)
  }

  const refresh = () => queryClient.invalidateQueries({ queryKey: addressesQueryKey })

  const saveMutation = useMutation({
    mutationFn: (body: AddressBody) => (typeof editing === 'number' ? updateAddress(editing, body) : createAddress(body)),
    onSuccess: () => {
      refresh()
      setEditing(null)
      if (redirect) navigate(redirect)
    },
    onError: (error) => {
      // Loi 400 tung o tu backend: hien duoi dung o nhap
      const { fieldErrors } = getApiError(error)
      for (const [field, message] of Object.entries(fieldErrors)) {
        if (field === 'lat' || field === 'lng') setPointError(message)
        else if (field in schema.shape) setError(field as keyof FormValues, { message })
      }
    },
  })
  const defaultMutation = useMutation({ mutationFn: setDefaultAddress, onSuccess: refresh })
  const deleteMutation = useMutation({ mutationFn: deleteAddress, onSuccess: refresh })
  const listError = defaultMutation.error ?? deleteMutation.error

  function onSubmit(values: FormValues) {
    if (typeof editing === 'number' && !addresses.some(a => a.id === editing)) {
      setPointError('Không tìm thấy địa chỉ đang sửa trong sổ địa chỉ. Hãy tải lại.')
      return
    }
    if (!point) {
      setPointError('Vui lòng chọn vị trí trên bản đồ')
      return
    }
    if (!confirmed || locating || resolving) {
      setPointError('Hãy xác nhận địa chỉ khớp ghim.')
      return
    }
    cancelLookup()
    saveMutation.mutate({ ...values, label: values.label || undefined, lat: point.lat, lng: point.lng })
  }

  function handleDelete(address: Address) {
    if (window.confirm(`Xóa địa chỉ "${address.label ?? address.addressLine}"?`)) {
      deleteMutation.mutate(address.id)
    }
  }

  return (
    <div className="mx-auto max-w-3xl space-y-4">
      <div className="flex items-center justify-between gap-2">
        <h1 className="text-2xl font-bold text-gray-900">Sổ địa chỉ</h1>
        {editing === null && (
          <button onClick={openNew} className="rounded-lg bg-green-600 px-4 py-2 text-sm font-medium text-white hover:bg-green-700">
            + Thêm địa chỉ
          </button>
        )}
      </div>
      {redirect && <p className="text-sm text-gray-600">Lưu địa chỉ xong sẽ quay lại trang thanh toán.</p>}

      {isLoading && <p className="text-gray-500">Đang tải...</p>}
      {!isLoading && addresses.length === 0 && editing === null && (
        <p className="rounded-xl border border-dashed p-6 text-center text-gray-500">Bạn chưa có địa chỉ giao hàng nào.</p>
      )}

      <ul className="space-y-3">
        {addresses.map((a) => (
          <li key={a.id} className="rounded-xl border border-gray-200 bg-white p-4">
            <div className="flex items-start justify-between gap-2">
              <div>
                <p className="font-medium text-gray-900">
                  {a.label ?? 'Địa chỉ'}
                  {a.isDefault && (
                    <span className="ml-2 rounded-full bg-green-100 px-2 py-0.5 text-xs font-semibold text-green-700">Mặc định</span>
                  )}
                </p>
                <p className="text-sm text-gray-600">
                  {a.receiverName} · {a.receiverPhone}
                </p>
                <p className="text-sm text-gray-500">{a.addressLine}</p>
              </div>
              <div className="flex flex-shrink-0 flex-col items-end gap-1 text-sm">
                <button onClick={() => openEdit(a)} className="text-green-600 hover:underline">
                  Sửa
                </button>
                {!a.isDefault && (
                  <button onClick={() => defaultMutation.mutate(a.id)} className="text-gray-600 hover:underline">
                    Đặt mặc định
                  </button>
                )}
                <button onClick={() => handleDelete(a)} className="text-red-600 hover:underline">
                  Xóa
                </button>
              </div>
            </div>
          </li>
        ))}
      </ul>
      {listError && <p className="text-sm text-red-600">{getApiError(listError).message}</p>}

      {editing !== null && (
        <form onSubmit={event => void handleSubmit(onSubmit)(event)} noValidate className="space-y-3 rounded-xl border border-gray-200 bg-white p-4">
          <p className="font-medium text-gray-800">{editing === 'new' ? 'Thêm địa chỉ' : 'Sửa địa chỉ'}</p>

          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="block text-sm text-gray-700">Tên gợi nhớ (không bắt buộc)</label>
              <input {...register('label')} className={fieldClass} placeholder="Nhà riêng, Công ty..." />
              {errors.label && <p className="mt-1 text-sm text-red-600">{errors.label.message}</p>}
            </div>
            <div>
              <label className="block text-sm text-gray-700">Người nhận</label>
              <input {...register('receiverName')} className={fieldClass} autoComplete="name" />
              {errors.receiverName && <p className="mt-1 text-sm text-red-600">{errors.receiverName.message}</p>}
            </div>
            <div>
              <label className="block text-sm text-gray-700">Số điện thoại</label>
              <input {...register('receiverPhone')} className={fieldClass} autoComplete="tel" inputMode="numeric" />
              {errors.receiverPhone && <p className="mt-1 text-sm text-red-600">{errors.receiverPhone.message}</p>}
            </div>
            <div>
              <label htmlFor="delivery-address" className="block text-sm text-gray-700">Địa chỉ giao hàng</label>
              <input id="delivery-address" aria-describedby="address-lookup-hint" {...register('addressLine')} onChangeCapture={() => cancelLookup()}
                onKeyDown={e => {
                  if (e.key === 'Enter' && !e.nativeEvent.isComposing) {
                    e.preventDefault()
                    if (!locating && !resolving) search(getValues('addressLine'))
                  }
                }} className={fieldClass} autoComplete="street-address" placeholder="Số nhà, đường, phường" />
              <div className="mt-2 flex gap-2">
                <button type="button" disabled={locating || resolving} onClick={() => search(getValues('addressLine'))}
                  className="rounded-lg border border-green-500 px-3 py-2 text-sm font-medium text-green-700 disabled:opacity-50">
                  Tìm trên bản đồ
                </button>
                <button type="button" disabled={locating || resolving} onClick={autoLocateCurrentPosition}
                  className="rounded-lg border border-green-500 px-3 py-2 text-sm font-medium text-green-700 disabled:opacity-50">
                  📍 Vị trí của tôi
                </button>
              </div>
              <p id="address-lookup-hint" role="status" className="mt-2 text-sm text-gray-600">
                {hint || 'Nhập địa chỉ và bấm Tìm, hoặc dùng Vị trí của tôi để lấy vị trí hiện tại.'}
              </p>
              {hits.length > 0 && <ul className="divide-y rounded-lg border">
                {hits.map(hit => <li key={hit.refId}><button type="button" onClick={() => void selectPlace(hit)}
                  className="block w-full p-3 text-left hover:bg-green-50 focus:bg-green-50">
                  <strong>{hit.name}</strong><span className="block text-sm text-gray-600">{hit.addressLine}</span>
                </button></li>)}
              </ul>}
              {errors.addressLine && <p className="mt-1 text-sm text-red-600">{errors.addressLine.message}</p>}
            </div>
          </div>

          <div>
            <label className="mb-1 block text-sm text-gray-700">Vị trí giao hàng trên bản đồ (dùng để tính phí ship)</label>
            <LocationPicker
              value={point}
              key={editing}
              cancelRevision={revision}
              onLocating={setLocating}
              onLocateStart={() => cancelLookup(false)}
              onChange={pickPoint}
            />
            {point && <label className="mt-3 flex items-center gap-2 text-sm font-medium">
              <input type="checkbox" checked={confirmed} disabled={locating || resolving}
                onChange={e => { setConfirmed(e.target.checked); setPointError(null) }} />
              Địa chỉ khớp ghim giao hàng. Nếu đổi địa điểm, hãy chọn lại ghim.
            </label>}
            {pointError && <p className="mt-1 text-sm text-red-600">{pointError}</p>}
          </div>

          <label className="flex items-center gap-2 text-sm text-gray-700">
            <input type="checkbox" {...register('isDefault')} />
            Đặt làm địa chỉ mặc định
          </label>

          {saveMutation.isError && Object.keys(getApiError(saveMutation.error).fieldErrors).length === 0 && (
            <p className="rounded bg-red-50 p-2 text-sm text-red-700">{getApiError(saveMutation.error).message}</p>
          )}

          <div className="flex gap-2">
            <button
              type="submit"
              disabled={saveMutation.isPending || locating || resolving}
              className="rounded-lg bg-green-600 px-4 py-2 text-sm font-medium text-white hover:bg-green-700 disabled:opacity-50"
            >
              {saveMutation.isPending ? 'Đang lưu...' : 'Lưu địa chỉ'}
            </button>
            <button type="button" onClick={() => { cancelLookup(); setEditing(null) }} className="rounded-lg border px-4 py-2 text-sm hover:bg-gray-50">
              Hủy
            </button>
          </div>
        </form>
      )}
    </div>
  )
}
