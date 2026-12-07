import { useState } from "react";
import { useCarga } from "../hooks/useCarga";
import { formatoCLP } from "../lib/formato";
import { pagoService, type MetodoCheckout } from "../services/pago.service";
import Modal from "./Modal";

const SOLO_SALDO: MetodoCheckout[] = ["SALDO"];

interface Props {
  saldo: number;
  total: number;
  ocupado: boolean;
  onCerrar: () => void;
  onConfirmar: (metodo: MetodoCheckout) => void;
}

export default function ConfirmacionPago({ saldo, total, ocupado, onCerrar, onConfirmar }: Props) {
  const [metodo, setMetodo] = useState<MetodoCheckout>("SALDO");
  const { datos: metodos, cargando, error, recargar } = useCarga(pagoService.metodos, SOLO_SALDO);
  const tarjetaDisponible = metodos.includes("TARJETA");
  const seleccion = tarjetaDisponible ? metodo : "SALDO";
  const pagaConSaldo = seleccion === "SALDO";
  const saldoInsuficiente = pagaConSaldo && saldo < total;
  const cerrar = () => {
    if (!ocupado) onCerrar();
  };

  return (
    <Modal
      abierto
      titulo="Confirmar pago"
      onCerrar={cerrar}
      pie={
        <>
          <button type="button" className="btn btn-secondary" onClick={cerrar} disabled={ocupado}>
            Cancelar
          </button>
          <button
            type="button"
            className="btn btn-success"
            onClick={() => onConfirmar(seleccion)}
            disabled={ocupado || saldoInsuficiente}
          >
            {ocupado
              ? "Procesando…"
              : pagaConSaldo
                ? "Pagar con saldo"
                : "Simular pago con tarjeta"}
          </button>
        </>
      }
    >
      {tarjetaDisponible && (
        <fieldset className="mb-3" disabled={ocupado}>
          <legend className="h6">Medio de pago</legend>
          <label className="form-check">
            <input
              type="radio"
              name="metodo-checkout"
              className="form-check-input"
              checked={pagaConSaldo}
              onChange={() => setMetodo("SALDO")}
            />
            Saldo de la billetera
          </label>
          <label className="form-check">
            <input
              type="radio"
              name="metodo-checkout"
              className="form-check-input"
              checked={!pagaConSaldo}
              onChange={() => setMetodo("TARJETA")}
            />
            Tarjeta de débito o crédito
          </label>
        </fieldset>
      )}
      {cargando && (
        <p className="small text-body-secondary" role="status">
          Cargando medios de pago…
        </p>
      )}
      {error && (
        <p className="small text-warning">
          No se pudieron consultar los medios de pago.{" "}
          <button
            type="button"
            className="btn btn-link btn-sm p-0"
            disabled={ocupado}
            onClick={() => void recargar()}
          >
            Reintentar
          </button>
        </p>
      )}
      {pagaConSaldo ? (
        <p>
          Saldo disponible en tu billetera <strong>{formatoCLP(saldo)}</strong>
        </p>
      ) : (
        <p className="small text-body-secondary">
          La autorización con tarjeta se simula para probar la compra.
        </p>
      )}
      {saldoInsuficiente && (
        <p className="small text-warning">El saldo de tu billetera no alcanza para este total.</p>
      )}
      <p className="small text-body-secondary mb-0">
        Total a pagar <strong>{formatoCLP(total)}</strong>
      </p>
    </Modal>
  );
}
