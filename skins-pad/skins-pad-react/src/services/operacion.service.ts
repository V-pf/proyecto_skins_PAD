import { solicitar } from "./http";
import type { EstadoOperacion } from "../components/operaciones/EstadoOperacionBadge";
import type { Evento } from "../components/operaciones/LineaDeTiempoOperacion";

export interface Operacion {
  id: number;
  pagoId: number;
  productoId: number;
  compradorId: string;
  vendedorId: string;
  nombre: string;
  precio: number;
  comision: number;
  estado: EstadoOperacion;
  retenido: boolean;
  historica: boolean;
  sincronizado: boolean;
  errorSincronizacion: string | null;
  vence: string | null;
  causa: string | null;
  creada: string;
  accionPendiente: string | null;
}

export interface VistaOperacion {
  operacion: Operacion;
  eventos: Evento[];
  metodo: string;
  pagoAtascado: boolean;
  simulado: boolean;
}

export type TipoHistorialUsuario = "todas" | "compras" | "ventas";

export interface ResumenOperacionUsuario
  extends Pick<
    Operacion,
    "id" | "pagoId" | "nombre" | "compradorId" | "vendedorId" | "estado" | "creada"
  > {
  precio: number | null;
  simulado: boolean | null;
}

export interface PaginaHistorialUsuario {
  filas: ResumenOperacionUsuario[];
  total: number;
  pagina: number;
  tamano: number;
}

export const operacionService = {
  listar: (vista: string, signal?: AbortSignal) =>
    solicitar<VistaOperacion[]>(
      `/operaciones?vista=${encodeURIComponent(vista)}`,
      "GET",
      undefined,
      signal,
    ),
  historialUsuario: (
    id: string,
    tipo: TipoHistorialUsuario,
    pagina: number,
    signal?: AbortSignal,
  ) => {
    const filtros = new URLSearchParams({ tipo, pagina: String(pagina) });
    return solicitar<PaginaHistorialUsuario>(
      `/operaciones/usuario/${encodeURIComponent(id)}?${filtros}`,
      "GET",
      undefined,
      signal,
    );
  },
  actuar: (id: number, accion: string, motivo: string) =>
    solicitar<VistaOperacion>(`/operaciones/${id}/${accion}`, "POST", { motivo }),
};
