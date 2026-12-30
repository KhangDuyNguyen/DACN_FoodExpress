// getCurrentPosition cannot be cancelled. Ignore both outcomes after an edit or session change.
export function currentPositionCallbacks(
  signal: AbortSignal,
  ownsSession: () => boolean,
  success: PositionCallback,
  failure: PositionErrorCallback,
) {
  const active = () => !signal.aborted && ownsSession()
  return {
    success(position: GeolocationPosition) { if (active()) success(position) },
    failure(error: GeolocationPositionError) { if (active()) failure(error) },
  }
}
