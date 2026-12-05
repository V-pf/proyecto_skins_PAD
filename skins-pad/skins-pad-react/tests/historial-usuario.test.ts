import { test } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import vm from "node:vm";
import ts from "typescript";
import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { createRequire } from "node:module";
const require = createRequire(import.meta.url);
type Nodo = React.ReactElement<{
  children?: React.ReactNode;
  "aria-label"?: string;
  onClick?: () => void;
  abierto?: boolean;
  titulo?: string;
  usuarioId?: string;
}>;
const usuarios = [
  {
    id: "u1",
    usuario: "Camila",
    correo: "camila@ejemplo.test",
    rol: "cliente",
  },
  {
    id: "u2",
    usuario: "BioBio",
    correo: "biobio@ejemplo.test",
    rol: "cliente",
  },
];

function cargar<T>(archivo: string, modulos: Record<string, unknown> = {}) {
  const fuente = fs.readFileSync(
    path.join(import.meta.dirname, "../src", archivo),
    "utf8",
  );
  const exports = {};
  const codigo = ts.transpileModule(fuente, {
    compilerOptions: {
      jsx: ts.JsxEmit.ReactJSX,
      module: ts.ModuleKind.CommonJS,
      target: ts.ScriptTarget.ES2020,
    },
  }).outputText;
  vm.runInNewContext(codigo, {
    exports,
    require(nombre: string) {
      if (nombre in modulos) return modulos[nombre];
      if (nombre === "react" || nombre === "react/jsx-runtime")
        return require(nombre);
      return { default: () => null };
    },
  });
  return exports as T;
}

function buscar(
  elemento: React.ReactNode,
  coincide: (n: Nodo) => unknown,
): Nodo | undefined {
  for (const nodo of React.Children.toArray(elemento)) {
    if (!React.isValidElement<Nodo["props"]>(nodo)) continue;
    if (coincide(nodo)) return nodo;
    const hijo = buscar(nodo.props.children, coincide);
    if (hijo) return hijo;
  }
}

test("el botón junto a Gestionar abre el historial de la cuenta seleccionada", () => {
  const estados = new Map<number, unknown>();
  let indice = 0;
  const Modal = () => null;
  const Historial = () => null;
  const { default: AdminUsuarios } = cargar<{
    default: (props: { integrado: boolean }) => React.ReactElement;
  }>("pages/AdminUsuarios.tsx", {
    react: {
      ...React,
      useState(inicial: unknown) {
        const posicion = indice++;
        if (!estados.has(posicion)) estados.set(posicion, inicial);
        return [
          estados.get(posicion),
          (valor: unknown) => estados.set(posicion, valor),
        ];
      },
    },
    "../lib/useOperacion": { useOperacion: () => ({}) },
    "../lib/useFormulario": {
      useFormulario: () => ({ valores: { motivo: "" } }),
    },
    "../context/AuthContext": { useAuth: () => ({ usuario: { id: "admin" } }) },
    "../context/TiendaContext": {
      useTienda: () => ({ usuarios, cargando: {} }),
    },
    "../components/Modal": { default: Modal },
    "../components/operaciones/HistorialUsuario": { default: Historial },
  });
  const inicial = AdminUsuarios({ integrado: true });
  const esBotonHistorial = (e: Nodo) =>
    e.type === "button" && e.props["aria-label"] === "Ver historial de BioBio";
  const fila = buscar(
    inicial,
    (e) => e.type === "tr" && buscar(e.props.children, esBotonHistorial),
  );
  assert.ok(
    buscar(
      fila,
      (e) => e.type === "button" && e.props.children === "Gestionar",
    ),
  );
  const boton = buscar(fila, esBotonHistorial);
  assert.ok(boton?.props.onClick);
  assert.equal(boton.props.children, "Historial");
  boton.props.onClick();
  indice = 0;
  const abierto = AdminUsuarios({ integrado: true });
  const modal = buscar(abierto, (e) => e.type === Modal && e.props.abierto);
  assert.ok(modal);
  assert.equal(modal.props.titulo, "Historial de BioBio");
  assert.equal(
    buscar(modal, (e) => e.type === Historial)?.props.usuarioId,
    "u2",
  );
});

test("el historial identifica compras y ventas desde la cuenta consultada", () => {
  const creada = "2026-11-28T19:00:00Z";
  const datos = {
    filas: [
      {
        id: 7,
        pagoId: 5,
        nombre: "AWP",
        compradorId: "u1",
        vendedorId: "u2",
        precio: 2000,
        estado: "COMPLETADA",
        creada,
      },
      {
        id: 4,
        pagoId: 2,
        nombre: "AK-47",
        compradorId: "u2",
        vendedorId: "u1",
        precio: null,
        estado: "REEMBOLSADA",
        creada,
      },
    ],
    total: 11,
    pagina: 0,
    tamano: 10,
  };
  const { default: Historial } = cargar<{
    default: React.ComponentType<{
      usuarioId: string;
      usuarios: typeof usuarios;
    }>;
  }>("components/operaciones/HistorialUsuario.tsx", {
    "../../hooks/useCarga": { useCarga: () => ({ datos }) },
    "../../lib/formato": { formatoCLP: (n: number) => "$" + n },
    "./EstadoOperacionBadge": cargar(
      "components/operaciones/EstadoOperacionBadge.tsx",
    ),
  });
  const html = renderToStaticMarkup(
    React.createElement(Historial, { usuarioId: "u1", usuarios }),
  );
  assert.match(html, /Compra · Completada/);
  assert.match(html, /Vendedor BioBio · \$2000/);
  assert.match(html, /Venta · Reembolsada al saldo/);
  assert.match(html, /Comprador BioBio · Precio no disponible/);
  assert.match(html, /Página 1 de 2/);
  assert.match(html, /<option value="compras">Compras<\/option>/);
  assert.match(html, /<option value="ventas">Ventas<\/option>/);
});
