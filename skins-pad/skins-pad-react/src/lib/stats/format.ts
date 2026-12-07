export const money = (n: number | null | undefined) =>
  n == null
    ? "No disponible"
    : new Intl.NumberFormat("es-CL", {
        style: "currency",
        currency: "CLP",
        maximumFractionDigits: 0,
      }).format(n);
export const number = (n: number | null | undefined) =>
  n == null ? "No disponible" : n.toLocaleString("es-CL", { maximumFractionDigits: 1 });
export const labels: Record<string, string> = {
  APROBADO: "Aprobadas",
  PENDIENTE: "Pendientes",
  RECHAZADO: "Rechazadas",
  REEMBOLSADO: "Reembolsadas",
  ACTIVO: "Activas",
  VENDIDO: "Vendidas",
  PENDIENTE_APROBACION: "Por aprobar",
  INACTIVO: "Inactivas / reservadas",
  ELIMINADO: "Retiradas",
  fn: "Recién fabricado",
  mw: "Casi nuevo",
  ft: "Algo desgastado",
  ww: "Bastante desgastado",
  bs: "Deplorable",
  na: "No aplica",
};
export function dateLabel(date: string, monthly = false) {
  return new Intl.DateTimeFormat(
    "es-CL",
    monthly
      ? { month: "short", year: "numeric", timeZone: "UTC" }
      : { day: "numeric", month: "short", timeZone: "UTC" },
  ).format(new Date(date.slice(0, 10) + "T12:00:00Z"));
}
export function csvCell(value: unknown) {
  let s = String(value ?? "");
  if (/^\s*[=+@\-\t\r]/.test(s)) s = "'" + s;
  return '"' + s.replace(/"/g, '""') + '"';
}
export function exportCsv(rows: unknown[][]) {
  const blob = new Blob(["\uFEFF" + rows.map((r) => r.map(csvCell).join(";")).join("\r\n")], {
    type: "text/csv;charset=utf-8;",
  });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = "skins-pad-ventas.csv";
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
