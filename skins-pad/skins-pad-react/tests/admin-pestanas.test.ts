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
function panel(seccion: "pagos" | "web" | undefined) {
  const exports = {} as typeof import("../src/pages/AdminPanel");
  const fuente = fs.readFileSync(
    path.resolve(import.meta.dirname, "../src/pages/AdminPanel.tsx"),
    "utf8",
  );
  vm.runInNewContext(
    ts.transpileModule(fuente, {
      compilerOptions: {
        jsx: ts.JsxEmit.ReactJSX,
        module: ts.ModuleKind.CommonJS,
      },
    }).outputText,
    {
      exports,
      require(nombre: string) {
        if (nombre === "react" || nombre === "react/jsx-runtime")
          return require(nombre);
        if (nombre === "react-router-dom")
          return {
            NavLink: ({
              to,
              children,
            }: {
              to: string;
              children: React.ReactNode;
            }) => React.createElement("a", { href: to }, children),
          };
        if (nombre.includes("TiendaContext"))
          return {
            useTienda: () => ({
              pagos: [],
              cargando: {},
              recargar: async () => {},
            }),
          };
        return {
          default: () =>
            React.createElement("div", { "data-modulo": nombre.slice(2) }),
        };
      },
    },
  );
  return renderToStaticMarkup(
    React.createElement(exports.default, { seccion }),
  );
}

test("Estadísticas es la pestaña inicial y no monta las gestiones", () => {
  const html = panel(undefined);
  assert.match(html, /<h1[^>]*>Estadísticas<\/h1>/);
  assert.match(html, /data-modulo="AdminEstadisticas"/);
  assert.doesNotMatch(
    html,
    /data-modulo="(?:Pagos|AdminUsuarios|AdminPublicaciones|AdminCategorias)"/,
  );
});
test("Gestor de Pagos monta exclusivamente la gestión de pagos", () => {
  const html = panel("pagos");
  assert.match(html, /<h1[^>]*>Gestor de Pagos<\/h1>/);
  assert.match(html, /data-modulo="Pagos"/);
  assert.doesNotMatch(
    html,
    /data-modulo="(?:AdminEstadisticas|AdminUsuarios|AdminPublicaciones|AdminCategorias)"/,
  );
});
test("Gestión web muestra la gestión de usuarios y publicaciones en ese orden", () => {
  const html = panel("web");
  assert.match(html, /<h1[^>]*>Gestión web<\/h1>/);
  assert.deepEqual(
    [...html.matchAll(/data-modulo="([^"]+)"/g)].map(([, modulo]) => modulo),
    ["AdminUsuarios", "AdminPublicaciones"],
  );
  assert.deepEqual(
    [...html.matchAll(/href="([^"]+)"/g)].map((m) => m[1]),
    ["/admin/estadisticas", "/admin/pagos", "/admin/web"],
  );
});
