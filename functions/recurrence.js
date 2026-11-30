const DAY = 86_400_000;

/** Converts a validated calendar date to a day number independent of DST. */
function dayNumber(value) {
  if (typeof value !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(value)) throw new Error("Data inválida.");
  const time = Date.parse(value + "T00:00:00Z");
  if (!Number.isFinite(time) || new Date(time).toISOString().slice(0, 10) !== value) {
    throw new Error("Data inválida.");
  }
  return time / DAY;
}

/** Finds the first scheduled date strictly after the completion day. */
function nextDate(startDate, period, completionDate) {
  const start = dayNumber(startDate);
  const elapsed = dayNumber(completionDate) - start;
  const steps = Math.max(0, Math.floor(elapsed / period) + 1);
  return new Date((start + steps * period) * DAY).toISOString().slice(0, 10);
}

module.exports = { dayNumber, nextDate };
