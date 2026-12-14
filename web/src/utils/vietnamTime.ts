const zone = 'Asia/Ho_Chi_Minh'
const clock = new Intl.DateTimeFormat('vi-VN', { timeZone: zone, hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
const time = new Intl.DateTimeFormat('vi-VN', { timeZone: zone, timeStyle: 'medium', dateStyle: 'short', hourCycle: 'h23' })
const compact = new Intl.DateTimeFormat('vi-VN', { timeZone: zone, hour: '2-digit', minute: '2-digit', day: '2-digit', month: '2-digit', hourCycle: 'h23' })
const calendar = new Intl.DateTimeFormat('sv-SE', { timeZone: zone, year: 'numeric', month: '2-digit', day: '2-digit' })

// ISO without offset is already a Vietnam wall time per the order API.
// Keep that clock unchanged, even when the browser is outside Vietnam.
function display(value: string | null, formatter: Intl.DateTimeFormat) {
  const parts = value?.match(/^(\d{4}-\d\d-\d\d)T([01]\d|2[0-3]):([0-5]\d)(?::([0-5]\d)(?:\.\d{1,9})?)?(Z|[+-]\d\d:\d\d)?$/)
  if (!parts || !value) return null
  const [, date, hh, mm, ss = '00', offset] = parts
  const day = new Date(date)
  if (!Number.isFinite(day.valueOf()) || day.toISOString().slice(0, 10) !== date) return null
  if (!offset) {
    if (formatter === clock) return hh + ':' + mm
    const [year, month, d] = date.split('-')
    return formatter === compact ? hh + ':' + mm + ' ' + d + '/' + month
      : hh + ':' + mm + ':' + ss + ' ' + d + '/' + month + '/' + year
  }
  const instant = new Date(value)
  return Number.isFinite(instant.valueOf()) ? formatter.format(instant) : null
}

export const vietnamClock = (value: string | null) => display(value, clock)
export const vietnamTime = (value: string | null) => display(value, time) ?? '—'
export const vietnamShort = (value: string | null) => display(value, compact) ?? '—'
export function businessDay(offsetDays = 0, now = new Date()) {
  const date = new Date(calendar.format(now))
  date.setUTCDate(date.getUTCDate() + offsetDays)
  return date.toISOString().slice(0, 10)
}
