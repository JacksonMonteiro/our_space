const test = require("node:test");
const assert = require("node:assert/strict");
const { dayNumber, nextDate } = require("./recurrence");

test("weekly recurrence advances past missed dates, including completion day", () => {
  assert.equal(nextDate("2026-11-02", 7, "2026-11-10"), "2026-11-16");
  assert.equal(nextDate("2026-11-02", 7, "2026-11-16"), "2026-11-23");
});
test("30-day recurrence remains anchored through month and year boundaries", () => {
  assert.equal(nextDate("2026-12-31", 30, "2027-02-09"), "2027-03-01");
});
test("invalid calendar dates are rejected", () => {
  assert.throws(() => dayNumber("2026-02-29"));
  assert.throws(() => dayNumber("2026-2-01"));
  assert.doesNotThrow(() => dayNumber("2028-02-29"));
});

test("60-day and custom intervals skip missed dates from the original anchor", () => {
  assert.equal(nextDate("2026-12-31", 60, "2027-03-15"), "2027-04-30");
  assert.equal(nextDate("2026-12-31", 1, "2026-12-31"), "2027-01-01");
  assert.equal(nextDate("2027-03-01", 365, "2027-03-01"), "2028-02-29");
});
