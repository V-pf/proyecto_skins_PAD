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
type Opciones = {
  simulado?: boolean;
  mediada?: boolean;
  entregaAnterior?: boolean;
  eventos?: { accion: string; nota?: string }[];
  metodo?: string;
  mensaje?: string;
};
function compilar(archivo: string) {
  const fuente = fs.readFileSync(
    path.join(import.meta.dirname, "../src", archivo),
    "utf8",
  );
  return ts.transpileModule(fuente, {
    compilerOptions: {
      jsx: ts.JsxEmit.ReactJSX,
      module: ts.ModuleKind.CommonJS,
      target: ts.ScriptTarget.ES2020,
    },
  }).outputText;
}

const badge = {};
vm.runInNewContext(
  compilar("components/operaciones/EstadoOperacionBadge.tsx"),
  { exports: badge, require },
);
const formato = {};
vm.runInNewContext(compilar("lib/formato.ts"), { exports: formato, require });
const lineaDeTiempo = {};
vm.runInNewContext(
  compilar("components/operaciones/LineaDeTiempoOperacion.tsx"),
  {
    exports: lineaDeTiempo,
    require: (nombre: string) =>
      nombre === "./EstadoOperacionBadge" ? badge : require(nombre),
  },
);

function vista(
  rol: "compras" | "ventas" | "excepciones",
  estado: string,
  {
    simulado = false,
    mediada = false,
    entregaAnterior = false,
    eventos,
    metodo,
    mensaje,
  }: Opciones = {},
) {
  const exports = {} as typeof import("../src/pages/Operaciones");
  const historial =
    eventos ??
    (mediada
      ? [{ accion: "RECIBIR_CUSTODIA" }]
      : entregaAnterior
        ? [{ accion: "ENTREGAR" }]
        : []);
  vm.runInNewContext(compilar("pages/Operaciones.tsx"), {
    exports,
    Date,
    require(nombre: string) {
      if (nombre === "react" || nombre === "react/jsx-runtime")
        return require(nombre);
      if (nombre === "react-router-dom") {
        return {
          Link: ({ to, children }: { to: string; children: React.ReactNode }) =>
            React.createElement("a", { href: to }, children),
          useLocation: () => ({ state: mensaje ? { mensaje } : null }),
        };
      }
      if (nombre.includes("useOperaciones")) {
        return {
          default: () => ({
            datos: [
              {
                operacion: {
                  id: 1,
                  pagoId: 1,
                  nombre: "AK-47",
                  estado,
                  precio: 1000,
                  comision: 50,
                  retenido:
                    !simulado &&
                    estado !== "PAGO_PENDIENTE" &&
                    !(mediada && estado === "ENTREGADA"),
                  vendedorId: "vendedor",
                  sincronizado: true,
                },
                eventos: historial.map((evento, indice) => ({
                  id: indice + 1,
                  estado,
                  actor: "SISTEMA",
                  fecha: "2026-11-20T15:00:00Z",
                  ...evento,
                })),
                metodo: metodo ?? (simulado ? "TARJETA" : "SALDO"),
                simulado,
              },
            ],
            error: "",
            cargando: false,
            recargar() {},
          }),
        };
      }
      if (nombre.includes("formato")) return formato;
      if (nombre.includes("operacion.service")) return { operacionService: {} };
      if (nombre.includes("EstadoOperacionBadge")) return badge;
      if (nombre.includes("LineaDeTiempoOperacion")) return lineaDeTiempo;
      if (nombre.includes("FormularioResena")) {
        return {
          default: () =>
            React.createElement("button", {}, "Calificar vendedor"),
        };
      }
      return { default: () => null };
    },
  });
  return renderToStaticMarkup(
    React.createElement(exports.default, { vista: rol }),
  );
}

test("la entrega del vendedor se habilita después de recibir la skin en custodia", () => {
  const retenida = vista("ventas", "PAGO_RETENIDO");
  assert.match(retenida, /Rechazar y reembolsar/);
  assert.doesNotMatch(retenida, /Marcar como entregada/);
  assert.doesNotMatch(
    vista("ventas", "ACEPTADA_POR_VENDEDOR"),
    /Marcar como entregada/,
  );
  assert.match(
    vista("ventas", "RECIBIDA_EN_CUSTODIA", { mediada: true }),
    /Marcar como entregada/,
  );
});

test("el comprador confirma y después puede reseñar", () => {
  const html = vista("compras", "ENTREGADA", { mediada: true });
  assert.match(html, /Confirmar recepción/);
  assert.match(html, /Reportar operación/);
  assert.doesNotMatch(
    html,
    /Confirmar recepción y liberar fondos|Abrir disputa|Marcar como entregada|Calificar vendedor/,
  );
  assert.match(
    vista("compras", "COMPLETADA", { mediada: true }),
    /Calificar vendedor/,
  );
  const custodia = vista("compras", "RECIBIDA_EN_CUSTODIA", { mediada: true });
  assert.match(
    custodia,
    /Si hay un problema con la entrega, usa <strong>Abrir disputa/,
  );
  assert.doesNotMatch(custodia, /Reportar operación/);
  assert.doesNotMatch(
    vista("ventas", "RECIBIDA_EN_CUSTODIA", { mediada: true }),
    /usa <strong>Abrir disputa/,
  );
});

test("el personal registra la recepción de la skin después del pago", () => {
  assert.doesNotMatch(
    vista("excepciones", "PAGO_PENDIENTE"),
    /Marcar skin recibida/,
  );
  assert.match(vista("excepciones", "PAGO_RETENIDO"), /Marcar skin recibida/);
  assert.doesNotMatch(vista("ventas", "PAGO_RETENIDO"), /Marcar skin recibida/);
  assert.doesNotMatch(
    vista("excepciones", "RECIBIDA_EN_CUSTODIA"),
    /Marcar skin recibida|Marcar como entregada/,
  );
});

test("administración conserva las acciones para resolver disputas", () => {
  const disputa = vista("excepciones", "EN_DISPUTA");
  assert.match(disputa, /Resolver a favor del comprador y reembolsar/);
  assert.match(disputa, /Resolver a favor del vendedor/);
  assert.match(
    vista("excepciones", "EN_DISPUTA", { entregaAnterior: true }),
    /Resolver y liberar al vendedor/,
  );
  assert.doesNotMatch(
    vista("excepciones", "ENTREGADA", { mediada: true }),
    /Resolver y liberar al vendedor/,
  );
});

test("el vendedor identifica el pago simulado por su etiqueta", () => {
  const html = vista("ventas", "PAGO_RETENIDO", { simulado: true });
  assert.match(html, /Pago simulado/);
  assert.match(html, /Rechazar compra/);
  assert.doesNotMatch(
    html,
    /Operación de demostración|Fondos en custodia|Rechazar y reembolsar/,
  );
});

test("los avisos identifican compras y ventas y el medio histórico tiene un nombre genérico", () => {
  const opciones = {
    metodo: "TRANSFERENCIA",
    mensaje: "Operación actualizada.",
  };
  const compra = vista("compras", "COMPLETADA", opciones);
  const venta = vista("ventas", "COMPLETADA", opciones);
  assert.match(compra, /<strong>Compra · <\/strong>Operación actualizada/);
  assert.match(venta, /<strong>Venta · <\/strong>Operación actualizada/);
  assert.match(compra, /Otro medio/);
  assert.doesNotMatch(compra, /transferencia/i);
  assert.doesNotMatch(venta, /transferencia/i);
});

test("Mis compras muestra estados y notas neutrales para operaciones simuladas", () => {
  const eventos = [
    {
      accion: "VERIFICAR",
      estado: "PAGO_RETENIDO",
      motivo: "Pago simulado. Pendiente de recepción por el personal.",
    },
    {
      accion: "AUTO_LIBERAR",
      estado: "COMPLETADA",
      motivo: "Compra de demostración completada por plazo.",
    },
    {
      accion: "RESOLVER_COMPRADOR",
      estado: "REEMBOLSADA",
      actor: "admin",
      motivo: "El equipo revisó la evidencia.",
    },
  ];
  const html = vista("compras", "PAGO_RETENIDO", { simulado: true, eventos });
  assert.match(html, /Compra registrada · esperando la skin/);
  assert.match(html, /Compra validada/);
  assert.match(html, /Pendiente de recepción por el personal/);
  assert.match(html, /Compra completada por plazo/);
  assert.match(html, /El equipo revisó la evidencia/);
  assert.doesNotMatch(
    html,
    /simulad|simulación|demostración|fictici|Reembolsada al saldo/i,
  );
  assert.match(
    vista("compras", "REEMBOLSADA", { simulado: true }),
    />Cancelada<\/span>/,
  );
  assert.match(
    vista("ventas", "PAGO_RETENIDO", { simulado: true, eventos }),
    /Pago simulado registrado/,
  );
  assert.match(vista("compras", "REEMBOLSADA"), /Reembolsada al saldo/);
});
