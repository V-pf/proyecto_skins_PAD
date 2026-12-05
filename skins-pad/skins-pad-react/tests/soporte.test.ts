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
type Usuario = { id: string; rol: "cliente" | "admin" } | null;
type Reporte = {
  tipo: "PUBLICACION" | "OPERACION";
  objetivoId: string;
  propietario?: string;
};
type Conversacion = {
  ticket: {
    mensajes: {
      id: number;
      autor: string;
      rol: string;
      contenido: string;
      fecha: string;
    }[];
    adjuntos: unknown[];
  };
};
function cargar<T>(archivo: string, usuario: Usuario = null): T {
  const exports = {};
  const code = ts.transpileModule(
    fs.readFileSync(path.join(import.meta.dirname, "../src", archivo), "utf8"),
    {
      compilerOptions: {
        jsx: ts.JsxEmit.ReactJSX,
        module: ts.ModuleKind.CommonJS,
        target: ts.ScriptTarget.ES2020,
      },
    },
  ).outputText;
  vm.runInNewContext(code, {
    exports,
    URL,
    require(n: string) {
      if (n === "react" || n === "react/jsx-runtime") return require(n);
      if (n === "react-router-dom")
        return {
          Link: ({ to, children }: { to: string; children: React.ReactNode }) =>
            React.createElement("a", { href: to }, children),
        };
      if (n.includes("AuthContext")) return { useAuth: () => ({ usuario }) };
      if (n.includes("soporte.service"))
        return cargar("services/soporte.service.ts");
      if (n.includes("ElementosSoporte"))
        return { fechaCaso: (x: string) => x, DialogoSoporte: () => null };
      if (n.includes("Evidencias"))
        return { AdjuntosCaso: () => null, EvidenciasInput: () => null };
      if (n === "./http") return {};
      throw Error(n);
    },
  });
  return exports as T;
}
function boton(usuario: Usuario, propietario: string) {
  return renderToStaticMarkup(
    React.createElement(
      cargar<{ default: React.ComponentType<Reporte> }>(
        "components/soporte/FormularioReporte.tsx",
        usuario,
      ).default,
      { tipo: "PUBLICACION", objetivoId: "1", propietario },
    ),
  );
}
test("reportar aparece para cliente ajeno y se oculta para dueño, administrador y visitante", () => {
  assert.match(
    boton({ id: "buyer", rol: "cliente" }, "seller"),
    /Reportar publicación/,
  );
  assert.equal(boton({ id: "seller", rol: "cliente" }, "seller"), "");
  assert.equal(boton({ id: "admin", rol: "admin" }, "seller"), "");
  assert.equal(boton(null, "seller"), "");
});
test("formulario explica que no sanciona automáticamente y limita descripción", () => {
  const Form = cargar<{ FormularioReporte: React.ComponentType<Reporte> }>(
    "components/soporte/FormularioReporte.tsx",
  ).FormularioReporte;
  const html = renderToStaticMarkup(
    React.createElement(Form, { tipo: "OPERACION", objetivoId: "2" }),
  );
  assert.match(html, /no bloquea automáticamente/);
  assert.match(html, /maxLength="4000"/);
  assert.match(html, /Enlaces de evidencia HTTPS/);
  assert.doesNotMatch(html, /name="(?:estado|prioridad|reportanteId)"/);
});
test("conversación escapa contenido sin ejecutar HTML y distingue respuesta de soporte", () => {
  const Vista = cargar<{ default: React.ComponentType<Conversacion> }>(
    "components/soporte/ConversacionTicket.tsx",
  ).default;
  const html = renderToStaticMarkup(
    React.createElement(Vista, {
      ticket: {
        mensajes: [
          {
            id: 1,
            autor: "admin",
            rol: "admin",
            contenido: "<script>alert(1)</script>",
            fecha: "2026-11-18",
          },
        ],
        adjuntos: [],
      },
    }),
  );
  assert.match(html, /&lt;script&gt;/);
  assert.doesNotMatch(html, /<script>/);
  assert.match(html, /<strong>Soporte<\/strong>/);
  assert.match(html, /aria-label="Conversación del ticket"/);
});
