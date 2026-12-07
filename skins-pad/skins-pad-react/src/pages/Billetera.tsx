import { useEffect, useRef, useState } from "react";
import { useAuth } from "../context/AuthContext";
import { solicitar } from "../services/http";
import { formatoCLP, fechaCorta } from "../lib/formato";
import { useOperacion } from "../lib/useOperacion";
import { useCarga } from "../hooks/useCarga";
import { pagoService, type MetodoCheckout } from "../services/pago.service";

type Retiro = { id: number; monto: number; fecha: string };
const METODOS_INICIALES: MetodoCheckout[] = [];
const RECARGA_MAXIMA = 50_000_000;

export default function Billetera() {
  const { usuario, refrescar } = useAuth();
  const { ejecutar, ocupado } = useOperacion();
  const [monto, setMonto] = useState("");
  const [montoRecarga, setMontoRecarga] = useState("");
  const [historial, setHistorial] = useState<Retiro[]>([]);
  const [aviso, setAviso] = useState("");
  const referenciaRetiro = useRef(crypto.randomUUID());
  const solicitudRecarga = useRef<{ monto: number; id: string } | null>(null);
  const medios = useCarga(pagoService.metodos, METODOS_INICIALES, Boolean(usuario));
  const importeRecarga = Number(montoRecarga);
  const recargaValida =
    Number.isInteger(importeRecarga) && importeRecarga >= 1 && importeRecarga <= RECARGA_MAXIMA;
  const permiteRecarga = medios.datos.includes("TARJETA");
  const ruta = "/usuarios/" + usuario?.id + "/retiros";
  // Al entrar a la billetera se consulta el historial de retiros de la cuenta.
  useEffect(() => {
    let activo = true;
    void refrescar();
    solicitar<Retiro[]>(ruta)
      .then((r) => {
        if (activo) setHistorial(r);
      })
      .catch((e) => {
        if (activo) setAviso(e.message);
      });
    return () => {
      activo = false;
    };
  }, [ruta, refrescar]);
  if (!usuario) return null;
  return (
    <main className="container py-4">
      <h1 className="mb-4">Billetera y retiros</h1>
      <section>
        <h2 className="h5">Saldo disponible</h2>
        <p className="display-6">{formatoCLP(usuario.saldo)}</p>
        {medios.error && (
          <p className="text-warning" role="alert">
            No se pudieron consultar los medios de recarga.{" "}
            <button
              type="button"
              className="btn btn-link btn-sm p-0"
              onClick={() => void medios.recargar()}
            >
              Reintentar
            </button>
          </p>
        )}
        {permiteRecarga && (
          <form
            className="stat-tile mb-4"
            onSubmit={(e) => {
              e.preventDefault();
              if (!recargaValida) return;
              void ejecutar(async () => {
                if (solicitudRecarga.current?.monto !== importeRecarga) {
                  solicitudRecarga.current = { monto: importeRecarga, id: crypto.randomUUID() };
                }
                await pagoService.recargarConTarjeta(importeRecarga, solicitudRecarga.current.id);
                solicitudRecarga.current = null;
                setMontoRecarga("");
                setAviso(`Se abonaron ${formatoCLP(importeRecarga)} a tu billetera.`);
                await refrescar();
              });
            }}
          >
            <h2 className="h5">Cargar fondos</h2>
            <p className="small text-body-secondary">
              Recarga con tarjeta de débito o crédito en modo de prueba, sin cargo bancario.
            </p>
            <div className="d-flex flex-wrap align-items-end gap-2">
              <label>
                Monto de la recarga (CLP)
                <input
                  className="form-control"
                  type="number"
                  min="1"
                  max={RECARGA_MAXIMA}
                  step="1"
                  required
                  value={montoRecarga}
                  onChange={(e) => setMontoRecarga(e.target.value)}
                />
              </label>
              <button
                type="submit"
                className="btn btn-primary"
                disabled={ocupado || !recargaValida}
              >
                Cargar con tarjeta
              </button>
            </div>
          </form>
        )}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void ejecutar(async () => {
              const importe = Number(monto);
              // Conserva la referencia si hay que reintentar el retiro.
              await solicitar(ruta, "POST", {
                monto: importe,
                referencia: referenciaRetiro.current,
              });
              referenciaRetiro.current = crypto.randomUUID();
              setMonto("");
              setAviso(`Retiro realizado. Se descontaron ${formatoCLP(importe)} de tu saldo.`);
              await refrescar();
              setHistorial(await solicitar<Retiro[]>(ruta));
            });
          }}
        >
          <label>
            Monto del retiro (CLP)
            <input
              required
              className="form-control"
              type="number"
              min="1"
              max={usuario.saldo}
              value={monto}
              onChange={(e) => setMonto(e.target.value)}
            />
          </label>
          <button
            type="submit"
            disabled={ocupado || usuario.saldo < 1}
            className="btn btn-primary ms-2"
          >
            {ocupado ? "Retirando…" : "Retirar fondos"}
          </button>
        </form>
        <p role="status">{aviso}</p>
        <h2 className="h5 mt-4">Historial de retiros</h2>
        {historial.length === 0 ? (
          <p>Historial vacío.</p>
        ) : (
          <ul>
            {historial.map((r) => (
              <li key={r.id}>
                Retiro #{r.id} · {fechaCorta(r.fecha.slice(0, 10))} · {formatoCLP(r.monto)}
              </li>
            ))}
          </ul>
        )}
      </section>
    </main>
  );
}
