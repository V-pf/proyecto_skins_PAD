import { useEffect, useMemo, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";
import ListaProductos from "../components/ListaProductos";
import Modal from "../components/Modal";
import Paginacion from "../components/Paginacion";
import Migas from "../components/Migas";
import { useTienda } from "../context/TiendaContext";
import { GRADOS, TIPOS } from "../lib/catalogos";
import FiltroRango, { type Rango } from "../components/FiltroRango";
import type { Grado, Tipo } from "../types";

const RANGO_VACIO: Rango = { min: null, max: null };
const SKINS_POR_PAGINA = 20;

type Orden = "relevancia" | "precio-asc" | "precio-desc" | "nombre";

function alternar<T>(lista: T[], valor: T): T[] {
  return lista.includes(valor) ? lista.filter((x) => x !== valor) : [...lista, valor];
}

export default function Catalogo() {
  const { productos, cargando } = useTienda();
  const [params, setParams] = useSearchParams();
  const categoria = params.get("categoria");

  // los filtros viven en el estado; los valores iniciales vienen de la URL
  // (catalogo?tipo=rifle desde la home, catalogo?q=awp desde el buscador)
  const [tipos, setTipos] = useState<Tipo[]>(() => {
    const t = params.get("tipo") as Tipo | null;
    return t && TIPOS.some((x) => x.valor === t) ? [t] : [];
  });
  const [grados, setGrados] = useState<Grado[]>(() => {
    const g = params.get("grado") as Grado | null;
    return g && GRADOS.some((x) => x.valor === g) ? [g] : [];
  });
  const [soloStattrak, setSoloStattrak] = useState(false);
  const [precio, setPrecio] = useState(RANGO_VACIO);
  const [desgaste, setDesgaste] = useState(RANGO_VACIO);
  const [reinicioRangos, setReinicioRangos] = useState(0);
  const mayorPrecio = useMemo(
    () => productos.reduce((max, p) => (p.estado === "activa" ? Math.max(max, p.precio) : max), 0),
    [productos],
  );
  const [texto, setTexto] = useState(params.get("q") ?? "");
  const [orden, setOrden] = useState<Orden>("relevancia");
  const [pagina, setPagina] = useState(1);
  const [movil, setMovil] = useState(false);
  const [filtrosAbiertos, setFiltrosAbiertos] = useState(false);
  const inicio = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const pantalla = window.matchMedia("(max-width: 991.98px)");
    const actualizar = () => {
      setMovil(pantalla.matches);
      if (!pantalla.matches) setFiltrosAbiertos(false);
    };
    actualizar();
    pantalla.addEventListener("change", actualizar);
    return () => pantalla.removeEventListener("change", actualizar);
  }, []);

  // si ya estás en el catálogo y usas el buscador de la cabecera, la URL
  // cambia pero el componente no se vuelve a crear: este efecto lo sincroniza
  useEffect(() => {
    setTexto(params.get("q") ?? "");
    const t = params.get("tipo") as Tipo | null;
    if (t && TIPOS.some((x) => x.valor === t)) setTipos([t]);
    const g = params.get("grado") as Grado | null;
    if (g && GRADOS.some((x) => x.valor === g)) setGrados([g]);
  }, [params]);

  // Aplica los filtros a las publicaciones activas y ordena el resultado según la opción elegida.
  const visibles = useMemo(() => {
    const busqueda = texto.trim().toLowerCase();
    const filtraFloat = desgaste.min !== null || desgaste.max !== null;
    const lista = productos.filter(
      (p) =>
        p.estado === "activa" &&
        (!categoria || p.categoriaId === Number(categoria)) &&
        (tipos.length === 0 || tipos.includes(p.tipo)) &&
        (grados.length === 0 || grados.includes(p.grado)) &&
        (!soloStattrak || p.stattrak) &&
        p.precio >= (precio.min ?? 0) &&
        (precio.max === null || p.precio <= precio.max) &&
        (!filtraFloat ||
          (p.float !== null &&
            p.float >= (desgaste.min ?? 0) &&
            (desgaste.desgaste && desgaste.max !== 1
              ? p.float < desgaste.desgaste.max
              : p.float <= (desgaste.max ?? 1)))) &&
        (busqueda === "" ||
          (p.nombre + " " + (p.descripcion ?? "")).toLowerCase().includes(busqueda)),
    );
    return [...lista].sort((a, b) => {
      if (orden === "precio-asc") return a.precio - b.precio;
      if (orden === "precio-desc") return b.precio - a.precio;
      if (orden === "nombre") return a.nombre.localeCompare(b.nombre, "es");
      return a.id - b.id;
    });
  }, [productos, tipos, grados, soloStattrak, precio, desgaste, texto, orden, categoria]);

  useEffect(() => {
    setPagina(1);
  }, [categoria, tipos, grados, soloStattrak, precio, desgaste, texto, orden]);

  const paginas = Math.max(1, Math.ceil(visibles.length / SKINS_POR_PAGINA));
  const actual = Math.min(pagina, paginas);
  const desde = (actual - 1) * SKINS_POR_PAGINA;
  const enPagina = visibles.slice(desde, desde + SKINS_POR_PAGINA);

  // Restablece los filtros y los parámetros de la URL.
  function limpiar() {
    setParams({});
    setTipos([]);
    setGrados([]);
    setSoloStattrak(false);
    setPrecio(RANGO_VACIO);
    setDesgaste(RANGO_VACIO);
    setReinicioRangos((prev) => prev + 1);
    setTexto("");
  }

  if (cargando.productos) return <p className="container py-4">Cargando catálogo…</p>;
  const filtros = (
    <form
      className="filtros"
      aria-label="Filtros del catálogo"
      onSubmit={(e) => e.preventDefault()}
    >
      <div className="d-flex justify-content-between align-items-center mb-3">
        {!movil && <h2 className="h6 mb-0">Filtros</h2>}
        <button type="button" className="btn btn-sm btn-link p-0" onClick={limpiar}>
          Limpiar
        </button>
      </div>
      <fieldset className="mb-3">
        <legend>Tipo de arma</legend>
        {TIPOS.map((t) => (
          <div className="form-check" key={t.valor}>
            <input
              className="form-check-input"
              type="checkbox"
              id={`tipo-${t.valor}`}
              checked={tipos.includes(t.valor)}
              onChange={() => setTipos((prev) => alternar(prev, t.valor))}
            />
            <label className="form-check-label" htmlFor={`tipo-${t.valor}`}>
              {t.etiqueta}
            </label>
          </div>
        ))}
      </fieldset>
      <fieldset className="mb-3">
        <legend>Grado de rareza</legend>
        {GRADOS.map((g) => (
          <div className="form-check" key={g.valor}>
            <input
              className="form-check-input"
              type="checkbox"
              id={`grado-${g.valor}`}
              checked={grados.includes(g.valor)}
              onChange={() => setGrados((prev) => alternar(prev, g.valor))}
            />
            <label className="form-check-label" htmlFor={`grado-${g.valor}`}>
              {g.etiqueta}
            </label>
          </div>
        ))}
      </fieldset>
      <div className="form-check mb-3">
        <input
          className="form-check-input"
          type="checkbox"
          id="solo-stattrak"
          checked={soloStattrak}
          onChange={(e) => setSoloStattrak(e.target.checked)}
        />
        <label className="form-check-label" htmlFor="solo-stattrak">
          Solo StatTrak™
        </label>
      </div>
      <FiltroRango
        key={"precio-" + reinicioRangos}
        tipo="precio"
        limite={Math.max(1, mayorPrecio)}
        rango={precio}
        cambiar={setPrecio}
      />
      <FiltroRango
        key={"float-" + reinicioRangos}
        tipo="float"
        limite={1}
        rango={desgaste}
        cambiar={setDesgaste}
      />
    </form>
  );
  return (
    <div className="container py-4">
      <Migas items={[{ texto: "Inicio", a: "/" }, { texto: "Catálogo" }]} />
      <h1 className="mb-4">Catálogo de skins</h1>
      <div className="row g-4 ancla-resultados" ref={inicio}>
        {!movil && (
          <div className="col-lg-3 d-none d-lg-block">
            <aside className="catalogo-panel-filtros">
              {filtros}
              <div className="mt-4">
                <h2 className="h6">¿Buscas algo específico?</h2>
                <p className="small text-body-secondary">
                  Escribe el nombre del arma y el patrón en el buscador, por ejemplo "AK-47" o
                  "Karambit".
                </p>
              </div>
            </aside>
          </div>
        )}

        <div className="col-lg-9">
          <div className="catalogo-barra d-flex flex-wrap gap-2 justify-content-between align-items-center mb-3">
            <div className="catalogo-busqueda d-flex gap-2">
              <label className="visually-hidden" htmlFor="buscar-catalogo">
                Buscar dentro del catálogo
              </label>
              <input
                type="search"
                className="form-control"
                id="buscar-catalogo"
                placeholder="Buscar por nombre..."
                value={texto}
                onChange={(e) => setTexto(e.target.value)}
              />
              <button
                type="button"
                className="btn btn-outline-light d-lg-none"
                aria-haspopup="dialog"
                onClick={() => setFiltrosAbiertos(true)}
              >
                Filtros
              </button>
            </div>
            <div className="d-flex align-items-center gap-2">
              <span className="small text-body-secondary" aria-live="polite">
                {visibles.length} resultado{visibles.length === 1 ? "" : "s"}
              </span>
              <label className="visually-hidden" htmlFor="orden-catalogo">
                Ordenar
              </label>
              <select
                className="form-select form-select-sm"
                id="orden-catalogo"
                style={{ width: "auto" }}
                value={orden}
                onChange={(e) => setOrden(e.target.value as Orden)}
              >
                <option value="relevancia">Más relevantes</option>
                <option value="precio-asc">Precio: menor a mayor</option>
                <option value="precio-desc">Precio: mayor a menor</option>
                <option value="nombre">Nombre A-Z</option>
              </select>
            </div>
          </div>
          {visibles.length === 0 ? (
            <p className="alert alert-secondary">
              No encontramos skins con esos filtros. Prueba quitando alguno.
            </p>
          ) : (
            <ListaProductos
              productos={enPagina}
              columnas="row-cols-1 row-cols-sm-2 row-cols-xl-3"
            />
          )}
          <Paginacion
            pagina={actual}
            total={paginas}
            etiqueta="Páginas del catálogo"
            cambiar={(siguiente) => {
              setPagina(siguiente);
              inicio.current?.scrollIntoView();
            }}
          />
        </div>
      </div>
      <Modal
        abierto={movil && filtrosAbiertos}
        titulo="Filtros del catálogo"
        desplazable
        onCerrar={() => setFiltrosAbiertos(false)}
        pie={
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => setFiltrosAbiertos(false)}
          >
            Ver resultados
          </button>
        }
      >
        {filtros}
      </Modal>
    </div>
  );
}
