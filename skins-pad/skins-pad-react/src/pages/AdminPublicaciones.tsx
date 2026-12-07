import { useOperacion } from "../lib/useOperacion";
import { useCallback, useState } from "react";
import type { FormEvent } from "react";
import { Link } from "react-router-dom";
import Modal from "../components/Modal";
import Campo from "../components/Campo";
import MenuCuenta from "../components/MenuCuenta";
import Migas from "../components/Migas";
import EstadoBadge from "../components/soporte/EstadoBadge";
import { CargaCaso, fechaCaso } from "../components/soporte/ElementosSoporte";
import { useTienda } from "../context/TiendaContext";
import { useCarga } from "../hooks/useCarga";
import {
  DESGASTES,
  ESTADO_PUBLICACION,
  descripcionPublicacionVisible,
  etiquetaTipo,
  imagenDe,
  infoGrado,
} from "../lib/catalogos";
import { formatoCLP, formatoFloat } from "../lib/formato";
import { useFormulario } from "../lib/useFormulario";
import type { Errores } from "../lib/useFormulario";
import { largo, seleccion } from "../lib/validaciones";
import { soporte, textoEnum } from "../services/soporte.service";
import type {
  PaginaReportesPublicacion,
  ResumenPublicacionReportada,
} from "../services/soporte.service";
import type { Producto } from "../types";

interface RechazoForm {
  [clave: string]: string | boolean;
  motivo: string;
  detalle: string;
}

const MOTIVOS = [
  { valor: "Precio fuera de mercado", etiqueta: "Precio fuera de mercado" },
  {
    valor: "Datos de la skin incompletos o incorrectos",
    etiqueta: "Datos de la skin incompletos o incorrectos",
  },
  {
    valor: "Imagen no corresponde al ítem",
    etiqueta: "Imagen no corresponde al ítem",
  },
  { valor: "Otro", etiqueta: "Otro" },
];

function requiereRevision(p: Producto) {
  return p.estado === "activa" && p.revisionApta == null;
}

function textoModeracion(p: Producto) {
  if (p.revisionApta === true) return "Apta";
  if (p.revisionApta === false) return "No apta";
  return requiereRevision(p) ? "Por revisar" : "—";
}

const SIN_REPORTES: ResumenPublicacionReportada[] = [];
const PAGINA_VACIA: PaginaReportesPublicacion = { reportes: [], tieneMas: false };

function DetalleRevision({ producto, categoria }: { producto: Producto; categoria?: string }) {
  const [pagina, setPagina] = useState(0);
  const cargar = useCallback(
    (signal: AbortSignal) => soporte.reportesDePublicacion(producto.id, pagina, signal),
    [producto.id, pagina],
  );
  const reportes = useCarga(cargar, PAGINA_VACIA);
  const imagenes = producto.imagenes ?? [];
  const principal = imagenes.find((imagen) => imagen.esPrincipal) ?? imagenes[0];
  const estado = ESTADO_PUBLICACION[producto.estado];
  const descripcion = descripcionPublicacionVisible(producto.descripcion);
  const atributos = [
    ["Vendedor", producto.vendedor],
    ["Precio", formatoCLP(producto.precio)],
    ["Tipo", etiquetaTipo(producto.tipo)],
    ["Categoría", categoria],
    ["Rareza", infoGrado(producto.grado).insignia],
    ["Desgaste", DESGASTES[producto.desgaste]?.nombre],
    ["Float", formatoFloat(producto.float ?? null)],
    ["StatTrak™", producto.stattrak ? "Sí" : "No"],
    ["Colección", producto.coleccion],
  ];

  return (
    <>
      <img
        src={principal?.urlImagen || imagenDe(producto.tipo)}
        alt={producto.nombre}
        className="w-100 object-fit-contain rounded mb-3"
        height={160}
      />
      {imagenes.length > 1 && (
        <div className="d-flex flex-wrap gap-2 mb-3">
          {imagenes
            .filter((imagen) => imagen !== principal)
            .map((imagen) => (
              <img
                key={imagen.id}
                src={imagen.urlImagen}
                alt={producto.nombre}
                className="object-fit-contain rounded"
                width={96}
                height={64}
                loading="lazy"
              />
            ))}
        </div>
      )}
      <h3 className="h5">{producto.nombre}</h3>
      <p className="d-flex align-items-center gap-2">
        <span className={`badge ${estado.clase}`}>{estado.texto}</span>
        {textoModeracion(producto)}
      </p>
      <dl className="row g-2">
        {atributos
          .filter(([, valor]) => valor)
          .map(([etiqueta, valor]) => (
            <div key={etiqueta} className="col-6">
              <dt className="small text-body-secondary">{etiqueta}</dt>
              <dd className="mb-0 text-break">{valor}</dd>
            </div>
          ))}
      </dl>
      {descripcion && <p className="text-break">{descripcion}</p>}
      {producto.revisionApta === false && producto.motivoRechazo && (
        <p className="text-break">
          <strong>Motivo del retiro</strong> {producto.motivoRechazo}
        </p>
      )}
      <section className="border-top pt-3">
        <h3 className="h6">Reportes de la publicación</h3>
        <CargaCaso {...reportes} />
        {!reportes.cargando && !reportes.error && !reportes.datos.reportes.length && (
          <p className="small mb-0">Sin reportes registrados.</p>
        )}
        <ul className="list-unstyled mb-0">
          {reportes.datos.reportes.map((reporte) => (
            <li className="border-bottom py-2" key={reporte.id}>
              <div className="d-flex align-items-center justify-content-between gap-2">
                <Link to={`/admin/soporte/reportes/${reporte.id}`}>Reporte #{reporte.id}</Link>
                <EstadoBadge estado={reporte.estado} />
              </div>
              <p className="small mb-0">
                {textoEnum(reporte.motivo)} · {fechaCaso(reporte.creada)}
              </p>
              {reporte.resolucion && <p className="small mb-0 text-break">{reporte.resolucion}</p>}
            </li>
          ))}
        </ul>
        {(pagina > 0 || reportes.datos.tieneMas) && (
          <div className="d-flex justify-content-between gap-2 mt-3">
            <button
              type="button"
              className="btn btn-sm btn-outline-light"
              onClick={() => setPagina(pagina - 1)}
              disabled={pagina === 0 || reportes.cargando}
            >
              Anterior
            </button>
            <button
              type="button"
              className="btn btn-sm btn-outline-light"
              onClick={() => setPagina(pagina + 1)}
              disabled={!reportes.datos.tieneMas || reportes.cargando}
            >
              Siguiente
            </button>
          </div>
        )}
      </section>
    </>
  );
}

export default function AdminPublicaciones({ integrado = false }: { integrado?: boolean }) {
  const Titulo = integrado ? "h3" : "h2";
  const { ejecutar, ocupado } = useOperacion();
  const { productos, categorias, actualizarProducto, cargando, recargar } = useTienda();
  const resumenReportes = useCarga(soporte.publicacionesReportadas, SIN_REPORTES);
  const [objetivoId, setObjetivoId] = useState<number | null>(null);
  const [detalleId, setDetalleId] = useState<number | null>(null);
  const [filtro, setFiltro] = useState("");
  const [aviso, setAviso] = useState("");

  const form = useFormulario<RechazoForm>(
    "revision",
    { motivo: "", detalle: "" },
    (v): Errores<RechazoForm> => ({
      motivo: seleccion(v.motivo),
      detalle: largo(v.detalle, 10, 300),
    }),
  );

  const objetivo = productos.find((p) => p.id === objetivoId) ?? null;
  const detalle = productos.find((p) => p.id === detalleId) ?? null;
  const reportesPorPublicacion = new Map(
    resumenReportes.datos.map((resumen) => [resumen.objetivoId, resumen]),
  );
  const sinRevisar = productos.filter(requiereRevision).length;

  function marcarApta(p: Producto) {
    void ejecutar(async () => {
      await actualizarProducto(p.id, { estado: "activa" });
      setAviso(
        p.estado === "activa"
          ? `«${p.nombre}» quedó marcada como apta.`
          : `«${p.nombre}» quedó marcada como apta. El vendedor puede volver a publicarla desde su inventario.`,
      );
    });
  }

  function marcarNoApta(e: FormEvent) {
    e.preventDefault();
    void ejecutar(async () => {
      if (!objetivo) return;
      if (!form.validar()) return;
      await actualizarProducto(objetivo.id, {
        estado: "rechazada",
        motivoRechazo: `${form.valores.motivo}: ${form.valores.detalle.trim()}`,
      });
      setAviso(
        `«${objetivo.nombre}» se retiró del catálogo. El vendedor puede consultar el motivo en Mis publicaciones.`,
      );
      setObjetivoId(null);
      form.reiniciar();
    });
  }

  function accionesModeracion(p: Producto) {
    return (
      <>
        <button
          type="button"
          className="btn btn-sm btn-outline-light"
          disabled={
            ocupado ||
            !(
              requiereRevision(p) ||
              (p.revisionApta === false && (p.estado === "rechazada" || p.estado === "eliminada"))
            )
          }
          onClick={() => marcarApta(p)}
        >
          Marcar apta
        </button>
        <button
          type="button"
          className="btn btn-sm btn-outline-light"
          disabled={ocupado || p.estado !== "activa"}
          onClick={() => {
            form.reiniciar();
            setDetalleId(null);
            setObjetivoId(p.id);
            setAviso("");
          }}
        >
          Marcar no apta
        </button>
      </>
    );
  }

  if (cargando.productos) return <p className="container py-4">Cargando catálogo…</p>;
  return (
    <div className={integrado ? "" : "container py-4"}>
      {!integrado && (
        <Migas
          items={[
            { texto: "Inicio", a: "/" },
            { texto: "Administración", a: "/admin/panel" },
            { texto: "Publicaciones" },
          ]}
        />
      )}
      <Titulo className="h4 mb-4">Publicaciones</Titulo>
      <div className="row g-4">
        {!integrado && <MenuCuenta activo="/admin/publicaciones" />}
        <div className={integrado ? "col-12" : "col-lg-9"}>
          {aviso && (
            <div className="alert alert-success" role="status">
              {aviso}
            </div>
          )}
          <div className="d-flex flex-wrap align-items-center gap-3 mb-3">
            <p role="status" className="mb-0">
              {sinRevisar} publicaciones activas por revisar.
            </p>
            <button
              type="button"
              className="btn btn-outline-light"
              disabled={ocupado}
              onClick={() =>
                void ejecutar(async () => {
                  await Promise.all([recargar(), resumenReportes.recargar()]);
                })
              }
            >
              Actualizar publicaciones
            </button>
          </div>
          {resumenReportes.error && (
            <div role="alert" className="alert alert-warning">
              No se pudieron consultar los reportes.
              <button
                type="button"
                className="btn btn-sm btn-outline-dark ms-2"
                onClick={() => void resumenReportes.recargar()}
              >
                Reintentar
              </button>
            </div>
          )}
          <label>
            Estado de publicación
            <select
              className="form-select mb-3"
              value={filtro}
              onChange={(e) => setFiltro(e.target.value)}
            >
              <option value="">Todos</option>
              {Object.entries(ESTADO_PUBLICACION).map(([k, v]) => (
                <option key={k} value={k}>
                  {v.texto}
                </option>
              ))}
            </select>
          </label>
          <div className="table-responsive mb-4">
            <table className="table align-middle">
              <caption>{productos.length} publicaciones en total</caption>
              <thead>
                <tr>
                  <th scope="col">Skin</th>
                  <th scope="col">Vendedor</th>
                  <th scope="col">Precio</th>
                  <th scope="col">Estado</th>
                  <th scope="col">Moderación</th>
                  <th scope="col">Reportes</th>
                  <th scope="col">
                    <span className="visually-hidden">Acciones</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {productos
                  .filter((p) => !filtro || p.estado === filtro)
                  .sort(
                    (a, b) =>
                      Number(requiereRevision(b)) - Number(requiereRevision(a)) || b.id - a.id,
                  )
                  .map((p) => {
                    const conteo = reportesPorPublicacion.get(String(p.id));
                    const estado = ESTADO_PUBLICACION[p.estado];
                    return (
                      <tr
                        key={p.id}
                        className={
                          p.id === objetivoId || p.id === detalleId
                            ? "fila-seleccionada"
                            : undefined
                        }
                      >
                        <td>{p.nombre}</td>
                        <td>{p.vendedor}</td>
                        <td>{formatoCLP(p.precio)}</td>
                        <td>
                          <span className={`badge ${estado.clase}`}>{estado.texto}</span>
                        </td>
                        <td>{textoModeracion(p)}</td>
                        <td>
                          {conteo ? (
                            <>
                              <span
                                className={`badge ${conteo.pendientes > 0 ? "text-bg-warning" : "text-bg-secondary"}`}
                              >
                                Reportada
                              </span>
                              <div className="small">
                                {conteo.total} {conteo.total === 1 ? "reporte" : "reportes"}
                                {conteo.pendientes > 0 &&
                                  ` · ${conteo.pendientes} pendiente${conteo.pendientes === 1 ? "" : "s"}`}
                              </div>
                            </>
                          ) : resumenReportes.cargaInicial ? (
                            "…"
                          ) : (
                            "—"
                          )}
                        </td>
                        <td>
                          <div className="d-flex flex-wrap gap-2">
                            <button
                              type="button"
                              className="btn btn-sm btn-outline-light"
                              aria-label={`Ver detalle de ${p.nombre}`}
                              onClick={() => setDetalleId(p.id)}
                            >
                              Ver detalle
                            </button>
                            {accionesModeracion(p)}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
              </tbody>
            </table>
          </div>

          <Modal
            abierto={detalle !== null}
            titulo={detalle ? `Publicación #${detalle.id}` : "Detalle de la publicación"}
            onCerrar={() => setDetalleId(null)}
            pie={detalle && accionesModeracion(detalle)}
            desplazable
          >
            {detalle && (
              <DetalleRevision
                key={detalle.id}
                producto={detalle}
                categoria={
                  categorias.find((categoria) => categoria.id === detalle.categoriaId)?.nombre
                }
              />
            )}
          </Modal>

          <Modal
            abierto={objetivo !== null}
            titulo="Retirar publicación"
            onCerrar={() => setObjetivoId(null)}
          >
            <form className="stat-tile" onSubmit={marcarNoApta} noValidate>
              {objetivo && (
                <p className="small text-body-secondary">
                  Se retirará <strong>{objetivo.nombre}</strong> de {objetivo.vendedor}.
                </p>
              )}
              <Campo
                form={form}
                nombre="motivo"
                tipo="select"
                etiqueta="Motivo"
                opciones={MOTIVOS}
                textoOpcionVacia="Selecciona un motivo"
              />
              <Campo
                form={form}
                nombre="detalle"
                tipo="textarea"
                maxLength={300}
                etiqueta="Detalle para el vendedor"
                ayuda={
                  <>
                    Mínimo 10 caracteres.
                    <span className="float-end">{form.valores.detalle.length}/300</span>
                  </>
                }
              />
              <button
                type="submit"
                className="btn btn-outline-light"
                disabled={!objetivo || ocupado}
              >
                {ocupado ? "Guardando…" : "Confirmar retiro"}
              </button>
            </form>
          </Modal>
        </div>
      </div>
    </div>
  );
}
