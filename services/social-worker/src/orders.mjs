// Private read-only order history. Never return checkout IDs, claims or redeemable codes.
export async function orders(sql, hash, page, mode) {
  const filter = mode === "test" ? "id GLOB 'cs_test_*'" :
    mode === "live" ? "id NOT GLOB 'cs_test_*'" : "1";
  const where = mode === "open" ? "code IS NULL" : "code IS NOT NULL AND " + filter;
  const rows = sql.exec("SELECT rowid AS nr,id,what,cents,at,code FROM pay WHERE " + where +
    " ORDER BY at DESC,rowid DESC LIMIT 21 OFFSET ?", page * 20).toArray();
  const result = await Promise.all(rows.slice(0,20).map(async r => {
    const used = r.code ? sql.exec("SELECT usedby FROM code WHERE hash = ?", await hash(r.code)).toArray()[0]?.usedby : null;
    return { nr:r.nr, at:r.at, what:r.what, cents:r.cents, test:r.id.startsWith("cs_test_"),
      stripe:r.id.startsWith("cs_"), confirmed:!!r.code, redeemedBy:used || null };
  }));
  return { rows:result, next:rows.length > 20 };
}

export async function receipt(sql, nr, stripe) {
  const row = sql.exec("SELECT id,cents FROM pay WHERE rowid = ?", nr).toArray()[0];
  if (!row || !/^cs_(test|live)_[a-zA-Z0-9]+$/.test(row.id)) return null;
  const r = await stripe("GET", "/v1/checkout/sessions/" + row.id);
  const x = r.body;
  if (!r.ok || x?.id !== row.id || x.currency !== "eur" || x.amount_subtotal !== row.cents || !Number.isSafeInteger(x.amount_total)) return null;
  if (x.payment_status !== "paid") return { paid:false, expired:x.status==="expired" };
  return { paid:true, total:x.amount_total, name:x.customer_details?.name || "", email:x.customer_details?.email || "" };
}
