package com.proyectomdweb.proyectomdweb.model;

import java.util.Arrays;
import java.util.List;

public enum Permiso {
    PANEL_VER("panel.ver", true),
    INDICADORES_VER("dashboard.indicadores", true),
    PRODUCTOS_VER("productos.ver", true),
    PRODUCTOS_EDITAR("productos.editar", true),
    PRODUCTOS_ELIMINAR("productos.eliminar", false),
    INVENTARIO_VER("inventario.ver", true),
    INVENTARIO_REPONER("inventario.reabastecer", true),
    PEDIDOS_VER("pedidos.ver", true),
    PEDIDOS_GESTIONAR("pedidos.cambiarEstado", true),
    ENTREGAS_PIN("pedidos.entregarConPin", true),
    ENTREGAS_FORZAR("pedidos.forzarEntregado", false),
    COMPROBANTES_VER("comprobantes.ver", true),
    RECLAMOS_GESTIONAR("reclamaciones.gestionar", true),
    INGRESOS_VER("ingresos.ver", false),
    TARIFAS_GESTIONAR("tarifas.gestionar", false),
    CUPONES_CREAR("cupones.crear", false);

    private final String codigo;
    private final boolean almacenero;

    Permiso(String codigo, boolean almacenero) {
        this.codigo = codigo;
        this.almacenero = almacenero;
    }
    public String codigo() { return codigo; }
    public boolean permite(Rol rol) {
        return rol == Rol.ADMIN || (rol == Rol.ALMACENERO && almacenero);
    }
    public static List<String> para(Rol rol) {
        return Arrays.stream(values()).filter(p -> p.permite(rol)).map(Permiso::codigo).toList();
    }
}
