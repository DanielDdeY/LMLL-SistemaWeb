export interface ProductoInicio {
 id: number; nombre: string; genero: string; imagenUrl: string; precioBase: number;
 disponibilidad: boolean; categoriaId: number; categoriaNombre: string;
}
export interface Inicio { productos: ProductoInicio[]; categorias: { id: number; nombre: string }[] }
export interface Panel { totalProductos: number; pedidosPendientes: number; totalClientes?: number; totalIngresos?: number }
export interface ResumenPedido { id: number; codigoSeguimiento: string; estado: string; fechaPedido: string | null; total: number }
export interface PaginaPedidos { contenido: ResumenPedido[]; numero: number; totalElementos: number; totalPaginas: number }
