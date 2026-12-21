import { useEffect, useRef, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { getApiError } from '../../api/apiError'
import {
  createOption, createOptionGroup, deleteOption, deleteOptionGroup, fetchOptionGroups, updateOption, updateOptionGroup,
  type MenuItemRow, type OptionDTO, type OptionGroupDTO,
} from '../../api/merchant'
import { optionLimitsError } from './optionLimits'

type Props = { rid: number; item: MenuItemRow; close: () => void }
type Edit = { kind: 'group'; group?: OptionGroupDTO } |
  { kind: 'option'; group: OptionGroupDTO; option?: OptionDTO }

const input = 'mt-1 block w-full rounded-lg border border-slate-300 bg-white px-3 py-2'
const primary = 'rounded-lg bg-orange-600 px-4 py-2 font-medium text-white disabled:opacity-50'
const button = 'py-2 text-sm font-medium text-orange-700 hover:underline'

export default function MerchantOptions({ rid, item, close }: Props) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [edit, setEdit] = useState<Edit | null>(null)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const client = useQueryClient()
  const key = ['merchantOptions', rid, item.id]
  const groups = useQuery({ queryKey: key, queryFn: () => fetchOptionGroups(rid, item.id) })
  useEffect(() => {
    const el = dialog.current!
    el.showModal()
    return () => el.close()
  }, [])
  const mutation = useMutation({
    mutationFn: (save: () => Promise<unknown>) => save(),
    onMutate: () => { setError(''); setSuccess('') },
    onError: err => setError(getApiError(err).message),
    onSuccess: async () => {
      await Promise.all([key, ['menu', rid]].map(queryKey => client.invalidateQueries({ queryKey })))
      setEdit(null)
      setSuccess('Đã lưu thay đổi.')
    },
  })
  const start = (value: Edit | null) => {
    setEdit(value)
    setError('')
    setSuccess('')
  }

  function save(form: FormData) {
    if (!edit || mutation.isPending) return
    const name = String(form.get('name')).trim()
    if (!name) { setError('Vui lòng nhập tên.'); return }
    if (edit.kind === 'group') {
      const group = edit.group
      const isRequired = form.has('required')
      const minSelect = isRequired ? Math.max(1, Number(form.get('min'))) : 0
      const maxSelect = Number(form.get('max'))
      const invalid = optionLimitsError(isRequired, minSelect, maxSelect,
        group?.options.filter(o => o.isAvailable).length ?? 0)
      if (invalid) { setError(invalid); return }
      const data = { name, minSelect, maxSelect, isRequired, sortOrder: group?.sortOrder ?? groups.data?.length ?? 0 }
      mutation.mutate(() => group ? updateOptionGroup(rid, item.id, group.id, data) : createOptionGroup(rid, item.id, data))
    } else {
      const { group, option } = edit
      const data = { name, extraPrice: Number(form.get('price')), isAvailable: form.has('available'),
        sortOrder: option?.sortOrder ?? group.options.length }
      if (!data.isAvailable && group.isRequired &&
        group.options.filter(o => o.id !== option?.id && o.isAvailable).length < Math.max(1, group.minSelect)) {
        setError('Hãy giảm số lượng tối thiểu hoặc bổ sung lựa chọn trước.')
        return
      }
      mutation.mutate(() => option ? updateOption(rid, item.id, group.id, option.id, data) :
        createOption(rid, item.id, group.id, data))
    }
  }

  return (
    <dialog ref={dialog} aria-labelledby="options-title" onCancel={event => {
      event.preventDefault()
      if (!mutation.isPending) { if (edit) start(null); else close() }
    }} className="m-auto max-h-[90dvh] w-[min(94vw,36rem)] overflow-auto rounded-2xl bg-white p-5 text-sm text-slate-900 shadow-xl backdrop:bg-black/45">
      <header className="mb-4 flex items-start justify-between gap-4">
        <h2 id="options-title" className="text-lg font-semibold break-words">Tùy chọn · {item.name}</h2>
        <button className={button} disabled={mutation.isPending} onClick={close}>Đóng</button>
      </header>
      {error && <p role="alert" className="mb-3 text-red-700">{error}</p>}
      {success && <p role="status" className="mb-3 text-green-700">{success}</p>}
      {groups.isPending ? <p>Đang tải tùy chọn…</p> : groups.isError ? (
        <p role="alert">Không tải được tùy chọn. <button className={button} onClick={() => groups.refetch()}>Thử lại</button></p>
      ) : edit ? (
        <form onSubmit={e => { e.preventDefault(); save(new FormData(e.currentTarget)) }}>
          <fieldset disabled={mutation.isPending} className="space-y-3">
            <legend className="mb-3 font-semibold">{edit.kind === 'group' ? 'Nhóm tùy chọn' : edit.group.name}</legend>
            <label className="block">Tên
              <input className={input} name="name" required maxLength={100}
                defaultValue={edit.kind === 'group' ? edit.group?.name : edit.option?.name} />
            </label>
            {edit.kind === 'group' ? <GroupFields group={edit.group} /> : <>
              <label className="block">Giá cộng thêm (đ)
                <input type="number" name="price" className={input} min={0} step={1} required defaultValue={edit.option?.extraPrice ?? 0} />
              </label>
              <label><input type="checkbox" name="available" defaultChecked={edit.option?.isAvailable ?? true} /> Đang bán</label>
            </>}
            <div className="mt-4 flex items-center gap-4">
              <button type="submit" className={primary}>{mutation.isPending ? 'Đang lưu…' : 'Lưu'}</button>
              <button type="button" className={button} onClick={() => start(null)}>Hủy</button>
            </div>
          </fieldset>
        </form>
      ) : (
        <fieldset className="space-y-4" disabled={mutation.isPending}>
          {groups.data.length === 0 && <p>Chưa có tùy chọn. Hãy tạo nhóm trước khi thêm lựa chọn.</p>}
          {groups.data.map(group => (
            <section key={group.id} className="rounded-xl border border-slate-200 p-3">
              <div className="flex flex-wrap items-center gap-x-3">
                <h3 className="mr-auto font-semibold break-all">{group.name}</h3>
                <button className={button} onClick={() => start({ kind: 'group', group })}>Sửa nhóm</button>
                <button className="text-red-700" onClick={() => {
                  if (confirm(`Xóa nhóm “${group.name}” và tất cả lựa chọn bên trong?`))
                    mutation.mutate(() => deleteOptionGroup(rid, item.id, group.id))
                }}>Xóa nhóm</button>
              </div>
              <p className="mb-2 text-xs text-slate-600">{group.isRequired ? `Bắt buộc chọn từ ${Math.max(1, group.minSelect)} đến ${group.maxSelect}` : `Tùy chọn tối đa ${group.maxSelect}`}</p>
              {group.options.map(o => (
                <div key={o.id} className="flex flex-wrap items-center gap-x-3 border-t border-slate-100">
                  <span className="mr-auto break-all">{o.name} · +{o.extraPrice.toLocaleString('vi-VN')}đ{!o.isAvailable && ' · Hết hàng'}</span>
                  <button className={button} onClick={() => start({ kind: 'option', group, option: o })}>Sửa</button>
                  <button className="text-red-700" onClick={() => {
                    if (confirm(`Xóa “${o.name}”?`)) mutation.mutate(() => deleteOption(rid, item.id, group.id, o.id))
                  }}>Xóa</button>
                </div>
              ))}
              <button className={button} onClick={() => start({ kind: 'option', group })}>+ Thêm lựa chọn</button>
            </section>
          ))}
          <button className={primary} onClick={() => start({ kind: 'group' })}>+ Tạo nhóm</button>
        </fieldset>
      )}
    </dialog>
  )
}

function GroupFields({ group }: { group?: OptionGroupDTO }) {
  const [required, setRequired] = useState(group?.isRequired ?? false)
  return (
    <>
      <label className="block">
        <input type="checkbox" name="required" checked={required} onChange={e => setRequired(e.target.checked)} disabled={!group} /> Bắt buộc
      </label>
      {!group && <p className="text-slate-600">Sau khi tạo nhóm và thêm lựa chọn, bạn có thể bật chế độ bắt buộc.</p>}
      <div className="grid grid-cols-2 gap-3">
        <label>Tối thiểu
          <input key={String(required)} name="min" className={input} type="number" required min={required ? 1 : 0}
            max={20} disabled={!required} defaultValue={required ? Math.max(1, group?.minSelect ?? 1) : 0} />
        </label>
        <label>Tối đa
          <input name="max" type="number" className={input} required min={1} max={20} defaultValue={group?.maxSelect ?? 1} />
        </label>
      </div>
      <p className="text-xs text-slate-600">Chọn tối đa 1 cho size hoặc mức cay. Tăng giới hạn để chọn nhiều món thêm.</p>
    </>
  )
}
