import { useState } from "react";
import { useAuth } from "../context/AuthContext";
import { usuarioService } from "../services/usuario.service";
import { useOperacion } from "../lib/useOperacion";
import { perfilSteam, PREFIJO_STEAM, quitarPrefijoSteam } from "../lib/validaciones";
export default function Perfil() {
  const { usuario, refrescar } = useAuth();
  const { ejecutar, ocupado } = useOperacion();
  const [aviso, setAviso] = useState("");
  const [steamEditado, setSteamEditado] = useState<string | null>(null);
  const [errorSteam, setErrorSteam] = useState("");
  if (!usuario) return null;
  return (
    <main className="container py-4">
      <h1 className="mb-4">Editar perfil</h1>
      <div className="row g-3">
        <form
          className="col-lg-6"
          onSubmit={(e) => {
            e.preventDefault();
            setAviso("");
            const error = perfilSteam(steamEditado ?? "");
            setErrorSteam(error);
            if (error) return;
            const datos = new FormData(e.currentTarget);
            void ejecutar(async () => {
              await usuarioService.actualizarPerfil(usuario.id, {
                nombre: String(datos.get("nombre")),
                email: String(datos.get("email")),
                linkSteam: steamEditado ?? undefined,
              });
              // Actualiza la sesión para que los datos editados aparezcan en el resto de la aplicación.
              await refrescar();
              setSteamEditado(null);
              setAviso("Perfil actualizado.");
            });
          }}
        >
          <label className="d-block mb-3">
            Nombre completo
            <input
              className="form-control"
              name="nombre"
              required
              maxLength={120}
              defaultValue={usuario.nombre}
            />
          </label>
          <label className="d-block mb-3">
            Correo
            <input
              className="form-control"
              name="email"
              type="email"
              required
              defaultValue={usuario.correo}
            />
          </label>
          <div className="mb-3">
            <label className="form-label" htmlFor="perfil-linkSteam">
              Enlace a tu perfil de Steam (opcional)
            </label>
            <div className="input-group has-validation campo-con-prefijo">
              <span className="input-group-text" id="perfil-steam-prefijo">
                {PREFIJO_STEAM}
              </span>
              <input
                id="perfil-linkSteam"
                name="linkSteam"
                className={"form-control" + (errorSteam ? " is-invalid" : "")}
                aria-describedby={
                  "perfil-steam-prefijo" + (errorSteam ? " perfil-steam-error" : "")
                }
                aria-invalid={errorSteam ? true : undefined}
                maxLength={500}
                placeholder="id/tu-usuario"
                value={steamEditado ?? quitarPrefijoSteam(usuario.linkSteam ?? "")}
                onChange={(e) => {
                  setSteamEditado(quitarPrefijoSteam(e.currentTarget.value));
                  setErrorSteam("");
                }}
              />
              {errorSteam && (
                <div id="perfil-steam-error" className="invalid-feedback">
                  {errorSteam}
                </div>
              )}
            </div>
          </div>
          <button disabled={ocupado} className="btn btn-primary">
            Guardar cambios
          </button>
          <p role="status">{aviso}</p>
        </form>
      </div>
    </main>
  );
}
