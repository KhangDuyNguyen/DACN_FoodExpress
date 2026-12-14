// The controller sends two LocalDateTimes on the same server clock.
// Compare wall times on a neutral scale, never in the browser's local zone.
function stamp(value:string) {
  const match=/^(\d{4}-\d\d-\d\d)T(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,9})?)?(Z|[+-]\d\d:\d\d)?$/.exec(value)
  if (!match) return
  const day=Date.parse(match[1])
  if (!Number.isFinite(day)||new Date(day).toISOString().slice(0,10)!==match[1]) return
  const zoned=!!match[2]
  const ms=Date.parse(zoned?value:value+'Z')
  if (Number.isFinite(ms)) return {ms,zoned}
}

export function displayTime(s:string|null) {
  return !s?'Chưa có GPS':stamp(s)?s.replace('T',' ').replace(/\.\d+/,''):'Chưa rõ thời điểm'
}

export function gpsAge(updated:string|null, now:string) {
  if (!updated) return 'Chưa có GPS'
  const end=stamp(now), start=stamp(updated)
  if (!end||!start||end.zoned!==start.zoned||start.ms>end.ms) return 'Chưa rõ thời điểm'
  const sec=Math.floor((end.ms-start.ms)/1000)
  if(sec<60)return sec+' giây trước'
  if(sec<3600)return Math.floor(sec/60)+' phút '+sec%60+' giây trước'
  return Math.floor(sec/3600)+' giờ trước'
}
