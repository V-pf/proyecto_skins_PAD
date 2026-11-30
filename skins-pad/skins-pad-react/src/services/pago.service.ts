import { solicitar } from "./http";
import type { Pago } from "../lib/api";

export type MetodoCheckout = "SALDO" | "TARJETA";

interface SolicitudPago {
  productoIds: number[];
  metodo: MetodoCheckout;
  solicitudId: string;
}

export const pagoService = {
  listar: (usuarioId: string, admin: boolean, signal?: AbortSignal) =>
    solicitar<Pago[]>(admin ? "/pagos" : "/pagos/usuario/" + usuarioId, "GET", undefined, signal),
  metodos: (signal: AbortSignal) =>
    solicitar<MetodoCheckout[]>("/pagos/metodos", "GET", undefined, signal),
  pagar: (datos: SolicitudPago) => solicitar<Pago>("/pagos/checkout", "POST", datos),
  recargarConTarjeta: (monto: number, solicitudId: string) =>
    solicitar<void>("/pagos/recargas", "POST", { monto, solicitudId }),
};
