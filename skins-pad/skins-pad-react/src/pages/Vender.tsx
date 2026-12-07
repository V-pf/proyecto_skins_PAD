import { useRef, useState } from "react";
import { Link } from "react-router-dom";
import GraficoPreciosInventario from "../components/GraficoPreciosInventario";
import Paginacion from "../components/Paginacion";
import { useInventario } from "../hooks/useInventario";
import { inventarioService } from "../services/inventario.service";
import { useTienda } from "../context/TiendaContext";
import { DESGASTES, imagenDe } from "../lib/catalogos";
import { calcularTotales, COMISION, formatoCLP } from "../lib/formato";

const PRECIO_MAXIMO = 50_000_000;
const SKINS_POR_PAGINA = 6;

export default function Vender() {
  const { recargar: recargarTienda } = useTienda();
  const { datos, cargando, error, recargar } = useInventario();
  const [seleccion, setSeleccion] = useState<number | null>(null);
  const [precio, setPrecio] = useState("");
  const [ocupado, setOcupado] = useState(false);
  const [aviso, setAviso] = useState("");
  const [errorAccion, setErrorAccion] = useState("");
  const [pagina, setPagina] = useState(1);
  const inicio = useRef<HTMLDivElement>(null);
  const items = datos?.items ?? [];
  const paginas = Math.max(1, Math.ceil(items.length / SKINS_POR_PAGINA));
  const actual = Math.min(pagina, paginas);
  const desde = (actual - 1) * SKINS_POR_PAGINA;
  const enPagina = items.slice(desde, desde + SKINS_POR_PAGINA);
  const elegido = enPagina.find((v) => v.item.id === seleccion);
  const precioVenta = Number(precio);
  const precioValido =
    Number.isInteger(precioVenta) && precioVenta >= 1 && precioVenta <= PRECIO_MAXIMO;
  const totales = precioValido ? calcularTotales(precioVenta) : null;

  return (
    <main className="container py-4">
      <h1 className="mb-4">Mi inventario CS2</h1>
      {error && (
        <p role="alert" className="alert alert-danger">
          {error} <button onClick={recargar}>Reintentar</button>
        </p>
      )}
      {errorAccion && (
        <p role="alert" className="alert alert-danger">
          {errorAccion}
        </p>
      )}
      {aviso && (
        <p role="status" className="alert alert-success">
          {aviso} <Link to="/cliente/publicaciones">Ver mis publicaciones</Link>
        </p>
      )}
      {cargando && <p role="status">Cargando inventario…</p>}
      {datos && (
        <>
          {!datos.items.length && <p>Tu cuenta no tiene skins en el inventario.</p>}
          <div
            className="row row-cols-1 row-cols-sm-2 row-cols-xl-3 g-3 ancla-resultados"
            ref={inicio}
          >
            {enPagina.map(({ item, publicable, estadoPublicacion }) => (
              <div className="col" key={item.id}>
                <article
                  className={"card h-100 p-3 " + (seleccion === item.id ? "border-primary" : "")}
                >
                  {(item.imagen || item.tipo) && (
                    <img
                      src={item.imagen || imagenDe(item.tipo!)}
                      alt={item.nombre}
                      height={140}
                      style={{ objectFit: "contain" }}
                    />
                  )}
                  <h2 className="h6 mt-2">{item.nombre}</h2>
                  <p className="small">{item.desgaste && DESGASTES[item.desgaste]?.nombre}</p>
                  <p className="small text-body-secondary">
                    {estadoPublicacion === "RESERVADO"
                      ? "Reservado"
                      : !item.presente
                        ? "Ya no está en tu inventario"
                        : !item.intercambiable
                          ? "Ítem no habilitado para la venta"
                          : !item.tipo && !item.productoOrigenId
                            ? "Tipo de ítem no admitido para venta"
                            : estadoPublicacion && !publicable
                              ? "Publicación " + estadoPublicacion.toLowerCase().replace(/_/g, " ")
                              : "Disponible para publicar"}
                  </p>
                  <button
                    className="btn btn-outline-light mt-auto"
                    disabled={ocupado || cargando}
                    onClick={() => {
                      setSeleccion(item.id);
                      setPrecio("");
                      setAviso("");
                    }}
                  >
                    Seleccionar
                  </button>
                </article>
              </div>
            ))}
          </div>
          {elegido && (
            <section className="mt-4" key={elegido.item.id}>
              <h2 className="h4">{elegido.item.nombre}</h2>
              <GraficoPreciosInventario itemId={elegido.item.id} />
              {elegido.publicable && (
                <form
                  onSubmit={async (e) => {
                    e.preventDefault();
                    setOcupado(true);
                    setErrorAccion("");
                    setAviso("");
                    try {
                      await inventarioService.publicar(elegido.item.id, precioVenta);
                      setAviso("La skin ya está publicada en el catálogo.");
                      setSeleccion(null);
                      setPrecio("");
                      recargar();
                      await recargarTienda();
                    } catch (e) {
                      setErrorAccion(e instanceof Error ? e.message : "No se pudo publicar.");
                    } finally {
                      setOcupado(false);
                    }
                  }}
                >
                  <label className="d-block">
                    Precio de venta (CLP)
                    <input
                      className="form-control"
                      type="number"
                      min="1"
                      max={PRECIO_MAXIMO}
                      step="1"
                      required
                      value={precio}
                      onChange={(e) => setPrecio(e.target.value)}
                    />
                  </label>
                  <div aria-live="polite">
                    {totales && (
                      <div className="stat-tile mt-3">
                        <dl className="row gy-2 mb-0">
                          <div className="col-sm-6">
                            <dt>Recibirás como vendedor</dt>
                            <dd>{formatoCLP(totales.subtotal)}</dd>
                          </div>
                          <div className="col-sm-6">
                            <dt>Total que paga el comprador</dt>
                            <dd>{formatoCLP(totales.total)}</dd>
                          </div>
                        </dl>
                      </div>
                    )}
                  </div>
                  <p className="small mt-2">
                    El comprador paga un {COMISION * 100}% adicional de comisión
                    {totales ? ` (${formatoCLP(totales.comision)})` : ""}. La skin aparecerá de
                    inmediato en el catálogo.
                  </p>
                  <button className="btn btn-primary" disabled={ocupado || cargando}>
                    {ocupado ? "Publicando…" : "Publicar skin"}
                  </button>
                </form>
              )}
            </section>
          )}
          <Paginacion
            pagina={actual}
            total={paginas}
            etiqueta="Páginas del inventario"
            bloqueada={ocupado}
            cambiar={(siguiente) => {
              setPagina(siguiente);
              setSeleccion(null);
              setPrecio("");
              inicio.current?.scrollIntoView();
            }}
          />
        </>
      )}
    </main>
  );
}
