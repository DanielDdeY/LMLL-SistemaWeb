-- Selección de V2 con inventario inicial sintético. Solo DML dentro de la transacción de la muestra.
INSERT INTO categorias (id,nombre) VALUES (1,'Superiores'),(2,'Polos'),(3,'Pantalones');

INSERT INTO productos (id,categoria_id,nombre,genero,imagen_url,precio_base,disponibilidad) VALUES
(1,1,'Sudadera con Capucha','Unisex','/img/productos/sudadera-con-capucha.jpg',89.90,true),
(2,1,'Camisa de lino','Hombre','/img/productos/camisa-de-lino.jpg',51.50,true),
(3,2,'Polo Oversize','Unisex','/img/productos/polo-oversize.jpg',49.90,true),
(4,2,'Polo Básico Premium','Unisex','/img/productos/polo-basico-premium.jpg',39.90,false),
(5,3,'Jean Recto Clásico','Mujer','/img/productos/jean-recto-clasico.jpg',99.90,true),
(6,3,'Jean Skinny Ajustado','Hombre','/img/productos/jean-skinny-ajustado.jpg',109.90,true);

INSERT INTO producto_detalles (id,producto_id,nombre_completo,codigo,imagen_url,marca,talla,color,descripcion,stock,reservado,version,precio_base,precio_adicional) VALUES
(1,1,'Sudadera con Capucha Nike Negro S','SUD-CAP-S','/img/productos/sudadera-con-capucha.jpg','Nike','S','Negro','Algodón perchado con capucha y bolsillo canguro',0,0,0,89.90,0),
(2,1,'Sudadera con Capucha Nike Negro M','SUD-CAP-M','/img/productos/sudadera-con-capucha.jpg','Nike','M','Negro','Algodón perchado con capucha y bolsillo canguro',1,0,0,89.90,0),
(3,2,'Camisa de lino Zara Blanco S','CAM-LIN-S','/img/productos/camisa-de-lino.jpg','Zara','S','Blanco','Lino transpirable de manga larga',5,0,0,51.50,0),
(4,2,'Camisa de lino Zara Blanco M','CAM-LIN-M','/img/productos/camisa-de-lino.jpg','Zara','M','Blanco','Lino transpirable de manga larga',31,0,0,51.50,0),
(5,3,'Polo Oversize Nike Negro S','POL-OVE-S','/img/productos/polo-oversize.jpg','Nike','S','Negro','Algodón pesado de corte oversize',34,0,0,49.90,0),
(6,3,'Polo Oversize Nike Negro M','POL-OVE-M','/img/productos/polo-oversize.jpg','Nike','M','Negro','Algodón pesado de corte oversize',36,0,0,49.90,0),
(7,4,'Polo Básico Premium Zara Blanco S','POL-BAS-S','/img/productos/polo-basico-premium.jpg','Zara','S','Blanco','Algodón pima peruano de cuello redondo',32,0,0,39.90,0),
(8,4,'Polo Básico Premium Zara Blanco M','POL-BAS-M','/img/productos/polo-basico-premium.jpg','Zara','M','Blanco','Algodón pima peruano de cuello redondo',32,0,0,39.90,0),
(9,5,'Jean Recto Clásico Levi''s Celeste 30','JEA-REC-30','/img/productos/jean-recto-clasico.jpg','Levi''s','30','Celeste','Denim clásico de tiro alto y corte recto',36,0,0,99.90,0),
(10,5,'Jean Recto Clásico Levi''s Celeste 32','JEA-REC-32','/img/productos/jean-recto-clasico.jpg','Levi''s','32','Celeste','Denim clásico de tiro alto y corte recto',32,0,0,99.90,0),
(11,6,'Jean Skinny Ajustado Levi''s Azul Índigo 30','JEA-SKI-30','/img/productos/jean-skinny-ajustado.jpg','Levi''s','30','Azul Índigo','Denim stretch de calce ajustado',35,0,0,109.90,0),
(12,6,'Jean Skinny Ajustado Levi''s Azul Índigo 32','JEA-SKI-32','/img/productos/jean-skinny-ajustado.jpg','Levi''s','32','Azul Índigo','Denim stretch de calce ajustado',31,0,0,109.90,0);

INSERT INTO zonas_envio (id,nombre,activa) VALUES (1,'Lima Metropolitana',TRUE),(2,'Callao',TRUE),(3,'Provincias',TRUE);
