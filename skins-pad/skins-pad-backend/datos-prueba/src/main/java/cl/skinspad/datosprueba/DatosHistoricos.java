package cl.skinspad.datosprueba;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public final class DatosHistoricos {
    public static final ZoneId ZONA = ZoneId.of("America/Santiago");
    public static final String PREFIJO_PAGO = "COMPRA-HIST-";
    public static final String PREFIJO_ITEM = "historial-";
    public static final String PREFIJO_PUBLICACION = "Publicación de prueba del historial ";
    public static final String PERSONAL = "u2";
    public static final String CLAVE_PRUEBA = "Demo1234!";

    public record Cuenta(String alias, String nombre) {
        public String id() {
            return "hist-" + alias;
        }

        public String usuario() {
            return "hist_" + alias;
        }

        public String correo() {
            return usuario() + "@skinspad.example";
        }
    }

    public static final Cuenta CAMILA = new Cuenta("camila", "Camila Rojas");
    public static final Cuenta DIEGO = new Cuenta("diego", "Diego Soto");
    public static final Cuenta VALENTINA = new Cuenta("valentina", "Valentina Ruiz");
    public static final Cuenta LUCAS = new Cuenta("lucas", "Lucas Pérez");
    public static final Cuenta SOFIA = new Cuenta("sofia", "Sofía Muñoz");
    public static final List<Cuenta> CUENTAS = List.of(CAMILA, DIEGO, VALENTINA, LUCAS, SOFIA);

    public record Skin(
            String nombre,
            String tipo,
            String categoria,
            String grado,
            String desgaste,
            BigDecimal flotante,
            int precioBase,
            boolean stattrak) {}

    public static final Skin ASIIMOV =
            new Skin(
                    "AWP | Asiimov",
                    "francotirador",
                    "Rifles de francotirador",
                    "encubierto",
                    "ft",
                    new BigDecimal("0.28740"),
                    65000,
                    true);
    private static final Skin REDLINE =
            new Skin(
                    "AK-47 | Redline",
                    "rifle",
                    "Rifles",
                    "clasificado",
                    "ft",
                    new BigDecimal("0.24610"),
                    28500,
                    false);
    private static final Skin CYREX =
            new Skin(
                    "M4A1-S | Cyrex",
                    "rifle",
                    "Rifles",
                    "clasificado",
                    "mw",
                    new BigDecimal("0.10240"),
                    18000,
                    false);
    private static final Skin CONFIRMED =
            new Skin(
                    "USP-S | Kill Confirmed",
                    "pistola",
                    "Pistolas",
                    "encubierto",
                    "fn",
                    new BigDecimal("0.05120"),
                    43000,
                    true);
    private static final Skin HOT_ROD =
            new Skin(
                    "MP9 | Hot Rod",
                    "subfusil",
                    "Subfusiles",
                    "clasificado",
                    "fn",
                    new BigDecimal("0.04550"),
                    9000,
                    false);
    private static final Skin SAND =
            new Skin(
                    "P250 | Sand Dune",
                    "pistola",
                    "Pistolas",
                    "consumidor",
                    "bs",
                    new BigDecimal("0.56000"),
                    300,
                    false);

    private record ModeloAdicional(String codigo, Cuenta vendedor, Skin skin) {}

    private static final List<ModeloAdicional> MODELOS_ADICIONALES =
            List.of(
                    new ModeloAdicional(
                            "VULCAN",
                            CAMILA,
                            skin(
                                    "AK-47 | Vulcan",
                                    "rifle",
                                    "Rifles",
                                    "encubierto",
                                    "ft",
                                    "0.22150",
                                    112000,
                                    false)),
                    new ModeloAdicional(
                            "DESOLATE",
                            DIEGO,
                            skin(
                                    "M4A4 | Desolate Space",
                                    "rifle",
                                    "Rifles",
                                    "clasificado",
                                    "mw",
                                    "0.11250",
                                    12200,
                                    true)),
                    new ModeloAdicional(
                            "MECHA",
                            VALENTINA,
                            skin(
                                    "FAMAS | Mecha Industries",
                                    "rifle",
                                    "Rifles",
                                    "clasificado",
                                    "fn",
                                    "0.05420",
                                    8700,
                                    false)),
                    new ModeloAdicional(
                            "DRAGONFIRE",
                            LUCAS,
                            skin(
                                    "SSG 08 | Dragonfire",
                                    "francotirador",
                                    "Rifles de francotirador",
                                    "encubierto",
                                    "ft",
                                    "0.21480",
                                    18700,
                                    true)),
                    new ModeloAdicional(
                            "NEO-NOIR",
                            SOFIA,
                            skin(
                                    "AWP | Neo-Noir",
                                    "francotirador",
                                    "Rifles de francotirador",
                                    "encubierto",
                                    "mw",
                                    "0.10285",
                                    41600,
                                    false)),
                    new ModeloAdicional(
                            "SCAR-CYREX",
                            LUCAS,
                            skin(
                                    "SCAR-20 | Cyrex",
                                    "francotirador",
                                    "Rifles de francotirador",
                                    "clasificado",
                                    "mw",
                                    "0.11340",
                                    9600,
                                    false)),
                    new ModeloAdicional(
                            "WATER",
                            VALENTINA,
                            skin(
                                    "Glock-18 | Water Elemental",
                                    "pistola",
                                    "Pistolas",
                                    "clasificado",
                                    "ft",
                                    "0.22730",
                                    8500,
                                    false)),
                    new ModeloAdicional(
                            "PRINTSTREAM",
                            SOFIA,
                            skin(
                                    "Desert Eagle | Printstream",
                                    "pistola",
                                    "Pistolas",
                                    "encubierto",
                                    "mw",
                                    "0.10725",
                                    78000,
                                    true)),
                    new ModeloAdicional(
                            "FIVE-SEVEN",
                            CAMILA,
                            skin(
                                    "Five-SeveN | Case Hardened",
                                    "pistola",
                                    "Pistolas",
                                    "restringido",
                                    "ww",
                                    "0.41150",
                                    15500,
                                    false)),
                    new ModeloAdicional(
                            "BLOODSPORT",
                            DIEGO,
                            skin(
                                    "MP7 | Bloodsport",
                                    "subfusil",
                                    "Subfusiles",
                                    "encubierto",
                                    "ft",
                                    "0.23150",
                                    3400,
                                    false)),
                    new ModeloAdicional(
                            "NEON-RIDER",
                            SOFIA,
                            skin(
                                    "MAC-10 | Neon Rider",
                                    "subfusil",
                                    "Subfusiles",
                                    "encubierto",
                                    "mw",
                                    "0.09450",
                                    13200,
                                    false)),
                    new ModeloAdicional(
                            "PRIMAL-SABER",
                            LUCAS,
                            skin(
                                    "UMP-45 | Primal Saber",
                                    "subfusil",
                                    "Subfusiles",
                                    "clasificado",
                                    "ft",
                                    "0.25920",
                                    6800,
                                    true)),
                    new ModeloAdicional(
                            "NOVA-BEAST",
                            CAMILA,
                            skin(
                                    "Nova | Hyper Beast",
                                    "escopeta",
                                    "Escopetas",
                                    "clasificado",
                                    "fn",
                                    "0.04310",
                                    24000,
                                    true)),
                    new ModeloAdicional(
                            "TRANQUILITY",
                            VALENTINA,
                            skin(
                                    "XM1014 | Tranquility",
                                    "escopeta",
                                    "Escopetas",
                                    "clasificado",
                                    "mw",
                                    "0.11520",
                                    14700,
                                    false)),
                    new ModeloAdicional(
                            "MAG-HEAT",
                            DIEGO,
                            skin(
                                    "MAG-7 | Heat",
                                    "escopeta",
                                    "Escopetas",
                                    "restringido",
                                    "ft",
                                    "0.24300",
                                    1100,
                                    false)),
                    new ModeloAdicional(
                            "POWER-LOADER",
                            SOFIA,
                            skin(
                                    "Negev | Power Loader",
                                    "ametralladora",
                                    "Ametralladoras",
                                    "restringido",
                                    "mw",
                                    "0.09510",
                                    2200,
                                    false)),
                    new ModeloAdicional(
                            "NEBULA",
                            CAMILA,
                            skin(
                                    "M249 | Nebula Crusader",
                                    "ametralladora",
                                    "Ametralladoras",
                                    "restringido",
                                    "ft",
                                    "0.21210",
                                    1850,
                                    true)),
                    new ModeloAdicional(
                            "LIONFISH",
                            LUCAS,
                            skin(
                                    "Negev | Lionfish",
                                    "ametralladora",
                                    "Ametralladoras",
                                    "militar",
                                    "bs",
                                    "0.52100",
                                    650,
                                    false)),
                    new ModeloAdicional(
                            "FLIP-DOPPLER",
                            DIEGO,
                            skin(
                                    "★ Flip Knife | Doppler",
                                    "cuchillo",
                                    "Cuchillos",
                                    "especial",
                                    "fn",
                                    "0.02950",
                                    430000,
                                    false)),
                    new ModeloAdicional(
                            "HUNTSMAN-TIGER",
                            VALENTINA,
                            skin(
                                    "★ Huntsman Knife | Tiger Tooth",
                                    "cuchillo",
                                    "Cuchillos",
                                    "especial",
                                    "fn",
                                    "0.03620",
                                    295000,
                                    false)),
                    new ModeloAdicional(
                            "BOWIE-CASE",
                            LUCAS,
                            skin(
                                    "★ Bowie Knife | Case Hardened",
                                    "cuchillo",
                                    "Cuchillos",
                                    "especial",
                                    "ft",
                                    "0.26740",
                                    220000,
                                    false)),
                    new ModeloAdicional(
                            "AMPHIBIOUS",
                            SOFIA,
                            skin(
                                    "★ Sport Gloves | Amphibious",
                                    "guantes",
                                    "Guantes",
                                    "especial",
                                    "ft",
                                    "0.24380",
                                    490000,
                                    false)),
                    new ModeloAdicional(
                            "OVERTAKE",
                            CAMILA,
                            skin(
                                    "★ Driver Gloves | Overtake",
                                    "guantes",
                                    "Guantes",
                                    "especial",
                                    "mw",
                                    "0.10460",
                                    214000,
                                    false)),
                    new ModeloAdicional(
                            "SLAUGHTER",
                            DIEGO,
                            skin(
                                    "★ Hand Wraps | Slaughter",
                                    "guantes",
                                    "Guantes",
                                    "especial",
                                    "ww",
                                    "0.40850",
                                    225000,
                                    false)),
                    new ModeloAdicional(
                            "BATTLE-SCARRED",
                            VALENTINA,
                            skin(
                                    "Sticker | Battle Scarred (Holo)",
                                    "sticker",
                                    "Stickers",
                                    "clasificado",
                                    "na",
                                    null,
                                    5600,
                                    false)),
                    new ModeloAdicional(
                            "GOLD-WEB",
                            CAMILA,
                            skin(
                                    "Sticker | Gold Web (Foil)",
                                    "sticker",
                                    "Stickers",
                                    "clasificado",
                                    "na",
                                    null,
                                    3200,
                                    false)),
                    new ModeloAdicional(
                            "HOWLING-DAWN",
                            SOFIA,
                            skin(
                                    "Sticker | Howling Dawn",
                                    "sticker",
                                    "Stickers",
                                    "contrabando",
                                    "na",
                                    null,
                                    900000,
                                    false)));
    private static final int ITEMS_LIBRES_ADICIONALES_POR_CUENTA = 5;

    public enum EstadoCompra {
        COMPLETADA,
        PAGO_PENDIENTE,
        PAGO_RETENIDO,
        RECIBIDA_EN_CUSTODIA,
        ENTREGADA,
        EN_DISPUTA,
        REEMBOLSADA,
        CANCELADA
    }

    public record Compra(
            String codigo,
            Cuenta comprador,
            Cuenta vendedor,
            Skin skin,
            int dias,
            int precio,
            EstadoCompra estado,
            BigDecimal puntaje) {
        public String referencia() {
            return PREFIJO_PAGO + codigo;
        }

        public boolean vendida() {
            return estado == EstadoCompra.COMPLETADA || estado == EstadoCompra.ENTREGADA;
        }

        public boolean retenida() {
            return estado == EstadoCompra.PAGO_RETENIDO
                    || estado == EstadoCompra.RECIBIDA_EN_CUSTODIA
                    || estado == EstadoCompra.EN_DISPUTA;
        }

        public boolean enCustodia() {
            return estado == EstadoCompra.RECIBIDA_EN_CUSTODIA || estado == EstadoCompra.EN_DISPUTA;
        }

        public boolean reservada() {
            return retenida() || estado == EstadoCompra.PAGO_PENDIENTE;
        }

        public Publicacion publicacion() {
            var situacion = vendida() ? "VENDIDO" : reservada() ? "INACTIVO" : "ACTIVO";
            return new Publicacion(
                    codigo,
                    vendedor,
                    vendida() ? comprador : vendedor,
                    skin,
                    precio,
                    dias,
                    situacion,
                    reservada() || vendida() ? referencia() : null,
                    enCustodia() ? referencia() : null);
        }
    }

    public record Publicacion(
            String codigo,
            Cuenta vendedor,
            Cuenta propietario,
            Skin skin,
            int precio,
            int dias,
            String estado,
            String reserva,
            String custodia) {
        public String assetId() {
            return PREFIJO_ITEM + codigo;
        }

        public String descripcion() {
            return PREFIJO_PUBLICACION + codigo + ".";
        }

        public LocalDateTime fechaCreacion() {
            return dias == 0
                    ? LocalDateTime.now(ZONA).minusHours(6)
                    : LocalDate.now(ZONA).minusDays(dias).atTime(11, 0);
        }
    }

    public record ItemLibre(String codigo, Cuenta propietario, Skin skin) {
        public String assetId() {
            return PREFIJO_ITEM + "LIBRE-" + codigo;
        }
    }

    public static final List<Compra> COMPRAS = generarCompras();
    public static final List<Publicacion> PUBLICACIONES = generarPublicaciones();
    public static final List<ItemLibre> ITEMS_LIBRES = generarItemsLibres();

    private DatosHistoricos() {}

    private static Skin skin(
            String nombre,
            String tipo,
            String categoria,
            String grado,
            String desgaste,
            String flotante,
            int precioBase,
            boolean stattrak) {
        return new Skin(
                nombre,
                tipo,
                categoria,
                grado,
                desgaste,
                flotante == null ? null : new BigDecimal(flotante),
                precioBase,
                stattrak);
    }

    private static List<Compra> generarCompras() {
        int[] dias = {
            2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 23, 26, 28, 31, 33, 36, 38, 40, 43, 47, 50, 55, 58,
            63, 69, 75, 83, 89, 98, 107, 118, 132, 148, 165, 185, 207
        };
        var modelos = List.of(ASIIMOV, REDLINE, ASIIMOV, CYREX, CONFIRMED, ASIIMOV, HOT_ROD, SAND);
        var compras = new ArrayList<Compra>();
        for (int i = 0; i < dias.length; i++) {
            var vendedor =
                    switch (i) {
                        case 7 -> SOFIA;
                        case 18 -> LUCAS;
                        case 31 -> CAMILA;
                        default -> i % 3 != 2 ? DIEGO : VALENTINA;
                    };
            var comprador =
                    i % 10 == 5
                            ? (vendedor.equals(DIEGO) ? VALENTINA : DIEGO)
                            : List.of(CAMILA, LUCAS, SOFIA).get(i % 3);
            var skin = modelos.get(i % modelos.size());
            int precio = skin.precioBase() + skin.precioBase() * (i % 9 - 4) / 25;
            BigDecimal puntaje =
                    i % 4 == 3 && i != 7 && i != 31
                            ? null
                            : new BigDecimal(
                                    vendedor.equals(VALENTINA)
                                            ? (i % 2 == 0 ? "3.2" : "3.8")
                                            : (i % 2 == 0 ? "4.8" : "4.3"));
            compras.add(
                    new Compra(
                            "V" + (i + 1),
                            comprador,
                            vendedor,
                            skin,
                            dias[i],
                            precio,
                            EstadoCompra.COMPLETADA,
                            puntaje));
        }
        compras.add(
                new Compra(
                        "PENDIENTE",
                        CAMILA,
                        VALENTINA,
                        HOT_ROD,
                        0,
                        8750,
                        EstadoCompra.PAGO_PENDIENTE,
                        null));
        compras.add(
                new Compra(
                        "RETENIDA",
                        CAMILA,
                        DIEGO,
                        CYREX,
                        0,
                        18500,
                        EstadoCompra.PAGO_RETENIDO,
                        null));
        compras.add(
                new Compra(
                        "CUSTODIA",
                        LUCAS,
                        DIEGO,
                        REDLINE,
                        0,
                        28500,
                        EstadoCompra.RECIBIDA_EN_CUSTODIA,
                        null));
        compras.add(
                new Compra(
                        "ENTREGA",
                        SOFIA,
                        VALENTINA,
                        CONFIRMED,
                        1,
                        42000,
                        EstadoCompra.ENTREGADA,
                        null));
        compras.add(
                new Compra(
                        "DISPUTA",
                        CAMILA,
                        DIEGO,
                        ASIIMOV,
                        3,
                        63000,
                        EstadoCompra.EN_DISPUTA,
                        null));
        compras.add(
                new Compra(
                        "DEVUELTA",
                        LUCAS,
                        VALENTINA,
                        SAND,
                        12,
                        320,
                        EstadoCompra.REEMBOLSADA,
                        null));
        compras.add(
                new Compra(
                        "CANCELADA",
                        SOFIA,
                        DIEGO,
                        HOT_ROD,
                        21,
                        8900,
                        EstadoCompra.CANCELADA,
                        null));
        return List.copyOf(compras);
    }

    private static List<Publicacion> generarPublicaciones() {
        var todas = new ArrayList<>(COMPRAS.stream().map(Compra::publicacion).toList());
        todas.add(publicacion("CAT-AWP", DIEGO, ASIIMOV, 66000, "ACTIVO"));
        todas.add(publicacion("CAT-AK", VALENTINA, REDLINE, 28000, "ACTIVO"));
        todas.add(publicacion("CAT-USP", DIEGO, CONFIRMED, 44500, "ACTIVO"));
        todas.add(publicacion("CAT-M4", CAMILA, CYREX, 19000, "ACTIVO"));
        todas.add(publicacion("CAT-MP9", LUCAS, HOT_ROD, 8700, "ACTIVO"));
        todas.add(publicacion("CAT-P250", SOFIA, SAND, 330, "ACTIVO"));
        todas.add(publicacion("MODERADA", VALENTINA, CONFIRMED, 40500, "RECHAZADO"));
        todas.add(publicacion("RETIRADA", CAMILA, REDLINE, 27500, "ELIMINADO"));
        for (int i = 0; i < MODELOS_ADICIONALES.size(); i++) {
            var modelo = MODELOS_ADICIONALES.get(i);
            todas.add(
                    new Publicacion(
                            "CAT-" + modelo.codigo(),
                            modelo.vendedor(),
                            modelo.vendedor(),
                            modelo.skin(),
                            modelo.skin().precioBase(),
                            1 + i % 21,
                            "ACTIVO",
                            null,
                            null));
        }
        return List.copyOf(todas);
    }

    private static List<ItemLibre> generarItemsLibres() {
        var libres = new ArrayList<ItemLibre>();
        for (int cuenta = 0; cuenta < CUENTAS.size(); cuenta++) {
            var propietario = CUENTAS.get(cuenta);
            libres.add(new ItemLibre(propietario.alias(), propietario, ASIIMOV));
            // Alterna los propietarios para repartir categorías distintas en cada inventario.
            for (int indice = 0; indice < ITEMS_LIBRES_ADICIONALES_POR_CUENTA; indice++) {
                var modelo = MODELOS_ADICIONALES.get(indice * CUENTAS.size() + cuenta);
                libres.add(
                        new ItemLibre(
                                propietario.alias() + "-" + modelo.codigo(),
                                propietario,
                                modelo.skin()));
            }
        }
        return List.copyOf(libres);
    }

    private static Publicacion publicacion(
            String codigo, Cuenta vendedor, Skin skin, int precio, String estado) {
        return new Publicacion(codigo, vendedor, vendedor, skin, precio, 3, estado, null, null);
    }
}
