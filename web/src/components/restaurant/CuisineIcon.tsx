const paths: Record<string, string> = {
  'tất cả': 'M5 5h12v12H5z M23 5h12v12H23z M5 23h12v12H5z M23 23h12v12H23z',
  'đồ ăn nhanh': 'M5 16a15 11 0 0 1 30 0H5Z M4 22l8-2 10 4 13-4 M5 27h30q0 7-6 7H11q-6 0-6-7ZM14 11h1m5-3h1m4 3h1',
  'đồ uống': 'M10 12h20l-3 23H13z M8 12h24M20 12l3-8h6M12 20q4-3 8 0t8 0M18 25h1m3 4h1',
  'lẩu': 'M6 17h28v7q0 7-7 7H13q-7 0-7-7zM6 20H2v4h4M34 20h4v4h-4M13 35h14 M12 13q-3-2 0-5t0-4M20 13q-3-2 0-5t0-4M28 13q-3-2 0-5t0-4',
  'món hàn': 'M4 20h32q-1 14-16 14T4 20ZM5 19a15 10 0 0 1 30 0M14 19a6 6 0 0 1 12 0 M8 14l4 3M29 17l4-3 M23 9l8-6M28 10l8-5',
  'món nhật': 'M6 21h28v5q0 6-6 6H12q-6 0-6-6ZM3 21q2-12 12-12h10q10 0 12 12H3ZM17 9h6v23h-6ZM7 19l7-8M26 11l7 8',
  'món việt': 'M4 18h32a16 15 0 0 1-32 0ZM13 34h14M8 23h24 M12 12L34 3M12 12l24-4M12 12v6m4-7v7m4-7v7',
  'nướng': 'M5 19h30q-1 11-15 11T5 19ZM15 30l-3 6M25 30l3 6M10 23h20M12 16l2-5 4 2q0-6 4-10 1 6 6 9l1 4',
  'tráng miệng': 'M6 17h28v17H6z M6 17l10-6m10 0 8 6M6 24q4 5 7 0t7 0 7 0 7 0M6 30h28M24 10a4 4 0 1 1-8 0 4 4 0 0 1 8 0ZM20 6q0-3 5-4',
}

export default function CuisineIcon({name}: {name:string}) {
  return <svg viewBox="0 0 40 40" width="33" height="33" fill="none" stroke="currentColor"
    strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d={paths[name.trim().normalize('NFC').toLowerCase()] ?? 'M5 18h30a15 14 0 0 1-30 0ZM14 34h12M8 14q12-14 24 0'} />
  </svg>
}
