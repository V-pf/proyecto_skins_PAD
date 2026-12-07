import { useLocation } from "react-router-dom";
import { useCallback } from "react";
import { usuarioService } from "../services/usuario.service";
import type { Usuario } from "../types";
import { useCarga } from "./useCarga";

const VACIO: Usuario[] = [];
export function useUsuarios(usuario: Usuario | null) {
  const { pathname } = useLocation();
  const estadisticas = pathname === "/admin/estadisticas";
  const perfil = pathname.startsWith("/perfil/") ? pathname : "";
  const id = usuario?.id;
  const rol = usuario?.rol;
  // Administración carga el listado de cuentas. Las demás pantallas usan los datos públicos.
  const cargar = useCallback(
    (signal: AbortSignal) => usuarioService.listar(rol === "admin", signal),
    [id, rol, perfil],
  );
  return useCarga(cargar, VACIO, !estadisticas);
}
