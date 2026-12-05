// Each course unit has its own colour (the same on every page), always shown together with its
// code, so the colour is never the only way to tell course units apart.
const PALETTE_SIZE = 10

export function colorClass(courseUnitId) {
  return `cal-color-${courseUnitId % PALETTE_SIZE}`
}

export function eventClasses(event, base) {
  return `${base} ${colorClass(event.courseUnit.id)}${event.past ? ' past' : ''}`
}
