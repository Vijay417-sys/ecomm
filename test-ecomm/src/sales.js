export function sales(orders, group) {
  const totals = {};
  for (const o of orders.filter((o) => o.payment.status === "PAID")) {
    const d = new Date(o.payment.paidAt);
    if (group === "Weekly")
      d.setUTCDate(d.getUTCDate() - ((d.getUTCDay() + 6) % 7));
    const key = d
      .toISOString()
      .slice(0, group === "Yearly" ? 4 : group === "Monthly" ? 7 : 10);
    totals[key] = (totals[key] || 0) + Math.round(o.total * 100);
  }
  return Object.entries(totals)
    .sort()
    .map(([period, n]) => ({ period, amount: n / 100 }));
}
