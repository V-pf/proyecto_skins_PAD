interface Props {
  pagina: number;
  total: number;
  etiqueta: string;
  cambiar: (pagina: number) => void;
  bloqueada?: boolean;
}

export default function Paginacion({ pagina, total, etiqueta, cambiar, bloqueada = false }: Props) {
  if (total <= 1) return null;

  return (
    <nav
      className="d-flex flex-wrap align-items-center justify-content-center gap-3 mt-4"
      aria-label={etiqueta}
    >
      <button
        type="button"
        className="btn btn-outline-light"
        disabled={bloqueada || pagina === 1}
        onClick={() => cambiar(pagina - 1)}
      >
        Anterior
      </button>
      <span aria-live="polite">
        Página {pagina} de {total}
      </span>
      <button
        type="button"
        className="btn btn-outline-light"
        disabled={bloqueada || pagina === total}
        onClick={() => cambiar(pagina + 1)}
      >
        Siguiente
      </button>
    </nav>
  );
}
