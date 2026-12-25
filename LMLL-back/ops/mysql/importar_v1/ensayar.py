"""Ensayo local H1.2. No admite direcciones externas, volcados privados ni bases existentes."""
import argparse
import csv
import hashlib
import os
from pathlib import Path
import re
import secrets
import socket
import subprocess
import tempfile
import time
import zipfile
from contextlib import contextmanager
from decimal import Decimal

HERE = Path(__file__).resolve().parent
OPS = HERE.parent
APP = OPS.parents[1]
ARCHIVE = APP.parents[1] / "docs/migracion/h1-1.1/inicializacion-v1-sin-credenciales.sql.txt"
SHA = "d936afd75f4cfe01cdc180a6f9b5cbd69511fc68689c19adf932326904012897"
TABLES = ("usuarios", "categorias", "productos", "producto_detalles",
          "pedidos", "pedido_detalles", "ventas", "ventas_detalles")
TARGET = "h12_destino"
SOURCE = "v1_ensayo"


def read(path):
    return path.read_text(encoding="utf-8-sig")


def check(condition, message):
    if not condition:
        raise RuntimeError(message)


def fixture():
    text = read(ARCHIVE)
    check(hashlib.sha256(text.encode()).hexdigest() == SHA, "Se requiere la copia saneada aprobada en 1.1")
    # Solo se corrigen en memoria las tres erratas sintácticas identificadas en V1.
    return re.sub(r"^--(?=\S)", "-- ", text.replace("-INSERT INTO usuarios", "INSERT INTO usuarios"),
                  flags=re.MULTILINE)


def as_rows(text):
    return [line.split("\t") for line in text.splitlines() if line.strip()]


def csv_file(folder, name, header, rows):
    with (folder / name).open("x", encoding="utf-8-sig", newline="") as f:
        writer = csv.writer(f)
        writer.writerow(header)
        writer.writerows(rows)


class Ensayo:
    def __init__(self, mysql_bin, root):
        self.root = root
        self.bin = mysql_bin
        self.env = {k: v for k, v in os.environ.items()
                    if k.upper() in {"SYSTEMROOT", "TEMP", "TMP", "TMPDIR", "WINDIR", "PATH",
                                     "JAVA_HOME", "USERPROFILE", "COMSPEC", "LANG"}}
        self.env["HOME"] = str(root)
        self.pw, self.app_pw, self.mig_pw = (secrets.token_hex(32) for _ in range(3))
        self.data = root / "data"
        self.port = self.free_port()
        self.client = ["--no-defaults", "--protocol=TCP", "--host=127.0.0.1",
                       "--port=" + self.port, "--user=root"]
        self.connected = False

    @staticmethod
    def free_port():
        with socket.socket() as sock:
            sock.bind(("127.0.0.1", 0))
            return str(sock.getsockname()[1])

    def executable(self, name):
        exe = self.bin / (name + (".exe" if os.name == "nt" else ""))
        check(exe.is_file(), "Falta el ejecutable " + name)
        return str(exe)

    def run(self, command, data=None, mysql=False):
        env = self.env.copy()
        if mysql:
            env["MYSQL_PWD"] = self.pw
        return subprocess.run(command, env=env, cwd=self.root, input=data, capture_output=True, timeout=120)

    def query(self, db, statement, expected=None):
        check(self.connected, "Instancia sin identificar")
        data = statement if isinstance(statement, bytes) else statement.encode()
        command = [self.executable("mysql"), *self.client, "--batch", "--skip-column-names",
                   "--default-character-set=utf8mb4", "--skip-reconnect"]
        res = self.run(command + ([db] if db else []), data, mysql=True)
        if expected:
            check(res.returncode != 0 and expected.encode() in res.stderr,
                  "No se produjo el rechazo previsto: " + expected)
            return ""
        if res.returncode:
            # Informar número y línea, nunca datos de una sentencia o de un contacto.
            error = re.search(rb"ERROR \d+ \(\w+\)(?: at line \d+)?", res.stderr)
            raise RuntimeError((db or "servidor") + ": " + (error[0].decode() if error else "fallo de cliente SQL"))
        return res.stdout.decode("utf-8").strip()

    @contextmanager
    def instance(self):
        base = [self.executable("mysqld"), "--no-defaults", "--basedir=" + self.bin.parent.as_posix(),
                "--datadir=" + self.data.as_posix(), "--console"]
        version = self.run([self.executable("mysqld"), "--no-defaults", "--version"])
        check(b"8.4." in version.stdout, "El ensayo requiere MySQL 8.4")
        check(self.run(base + ["--initialize-insecure"]).returncode == 0, "No se pudo inicializar MySQL temporal")
        init = self.root / "init.sql"
        init.write_text(f"ALTER USER 'root'@'localhost' IDENTIFIED BY '{self.pw}';\n", encoding="ascii")
        args = base + ["--bind-address=127.0.0.1", "--port=" + self.port, "--mysqlx=OFF",
                       "--secure-file-priv=NULL", "--init-file=" + init.as_posix()]
        with (self.root / "mysql.log").open("wb") as log:
            server = subprocess.Popen(args, env=self.env, cwd=self.root, stdout=log, stderr=log)
            try:
                for _ in range(80):
                    check(server.poll() is None, "El servidor temporal se detuvo")
                    probe = self.run([self.executable("mysql"), *self.client, "-N", "-B", "--raw",
                                      "-e", "SELECT @@datadir"], mysql=True)
                    if not probe.returncode:
                        check(Path(probe.stdout.decode().strip()).resolve() == self.data.resolve(),
                              "El directorio del servidor no pertenece al ensayo")
                        self.connected = True
                        break
                    time.sleep(.4)
                check(self.connected, "No se identificó la instancia temporal")
                init.unlink()
                yield
            finally:
                try:
                    if self.connected and server.poll() is None:
                        self.run([self.executable("mysqladmin"), *self.client, "shutdown"], mysql=True)
                finally:
                    self.connected = False
                    try:
                        server.wait(timeout=30)
                    except subprocess.TimeoutExpired:
                        server.terminate()
                        server.wait(timeout=10)
                    time.sleep(.5)

    def create(self, db):
        self.query(None, f"CREATE DATABASE {db} CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;")

    def preflight(self, db, kind):
        rows = as_rows(self.query(db, read(OPS / "00_preflight.sql")))
        check(any(row[0] == kind for row in rows), f"Diagnóstico inesperado de {db}")
        print(db, kind)

    def dump(self, db):
        command = [self.executable("mysqldump"), *self.client, "--single-transaction", "--quick",
                   "--skip-comments", "--order-by-primary", "--set-gtid-purged=OFF", "--no-tablespaces",
                   "--skip-add-drop-table", "--skip-add-locks", "--default-character-set=utf8mb4", db]
        res = self.run(command, mysql=True)
        check(not res.returncode and b"CREATE TABLE" in res.stdout, "No se pudo respaldar " + db)
        return res.stdout

    @staticmethod
    def comparable(dump):
        # MySQL explicita el charset de algunas columnas al restaurar. La colación
        # fija el mismo charset. No normalizar INSERT, datos, índices ni contadores.
        return b"".join(
            line.replace(b" CHARACTER SET utf8mb4 COLLATE utf8mb4_", b" COLLATE utf8mb4_")
            if line.startswith(b"  `") else line
            for line in dump.splitlines(keepends=True)
        )

    def recover(self, db, restored):
        backup = self.root / (db + ".sql")
        backup.write_bytes(self.dump(db))
        self.create(restored)
        self.query(restored, backup.read_bytes())
        check(self.comparable(self.dump(restored)) == self.comparable(backup.read_bytes()), "El respaldo restaurado difiere de " + db)
        print(db, "restaurado en", restored, "con estructura y datos equivalentes")

    def boot(self, db, migrate, profile="dev"):
        jar = APP / "target/proyectomdweb-0.0.1-SNAPSHOT.jar"
        check(jar.is_file(), "Compilar el JAR con Maven Wrapper antes del ensayo")
        with zipfile.ZipFile(jar) as z:
            for path in (APP / "src/main/resources/db/migration").glob("*.sql"):
                check(path.read_bytes() == z.read("BOOT-INF/classes/db/migration/" + path.name),
                      "El JAR no coincide con las migraciones")
        java = Path(self.env["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
        config = dict(self.env, SPRING_PROFILES_ACTIVE=profile, SERVER_PORT="0", SERVER_ADDRESS="127.0.0.1",
                      DB_URL=f"jdbc:mysql://127.0.0.1:{self.port}/{db}?allowPublicKeyRetrieval=true&useSSL=false",
                      DB_USERNAME="app", DB_PASSWORD=self.app_pw, JWT_SECRET=secrets.token_hex(32),
                      PAYU_ENV="disabled", DEMO_DATA_ENABLED="false")
        if profile == "prod":
            config.update(APP_URL_PUBLICA="https://tienda.example.test", COOKIE_SECURE="true")
        if migrate:
            config.update(FLYWAY_ENABLED="true", FLYWAY_USER="migrador", FLYWAY_PASSWORD=self.mig_pw)
        log_path = self.root / (db + ".log")
        with log_path.open("wb") as log:
            proc = subprocess.Popen([str(java), "-jar", str(jar)], cwd=self.root, env=config,
                                    stdout=log, stderr=log)
            try:
                for _ in range(160):
                    check(proc.poll() is None, "Falló el arranque del JAR en " + db)
                    if b"Started ProyectomdwebApplication" in log_path.read_bytes():
                        print(db, "validado por Hibernate")
                        return
                    time.sleep(.5)
                raise TimeoutError("No se completó el arranque del JAR")
            finally:
                if proc.poll() is None:
                    proc.terminate()
                proc.wait(timeout=30)


    def review(self, db=SOURCE):
        return as_rows(self.query(db, read(HERE / "10_revision.sql")))

    def convert(self, *, mutate="", rejection=None, trial="", cases=False):
        findings = self.review("v1_casos" if cases else SOURCE)
        check(not any(row[0] == "BLOQUEO" for row in findings), "Excepciones bloqueantes, lote retenido")
        conversion = read(HERE / "20_convertir.sql")
        if trial:
            conversion = conversion.replace("START TRANSACTION WITH CONSISTENT SNAPSHOT;",
                                            "START TRANSACTION WITH CONSISTENT SNAPSHOT;\n" + trial)
        commit = "ROLLBACK;" if trial else "COMMIT;"
        script = "\n".join([
            "SET @ensayo_v1=1;",
            conversion, mutate, read(OPS / "verificar_conciliacion.sql"),
            "INSERT INTO control_conversion VALUES ('coincidencia de filas',@diferencias);",
            commit,
        ])
        if cases:
            script = script.replace("v1_ensayo.", "v1_casos.")
        return self.query("h12_casos" if cases else TARGET, script, rejection)

    def test_edges(self):
        # Solo transacciones desechables sobre la restauración, antes del caso de referencia.
        trial = """
            INSERT INTO v1_ensayo.pedidos(id,usuario_id,total,estado) VALUES
              (131,1,80,'PENDIENTE'),(132,1,40,'ENVIADO'),(133,1,21,'CANCELADO');
            INSERT INTO v1_ensayo.ventas(id,pedido_id,tipo_comprobante,serie_correlativo,metodo_pago,subtotal,igv,total)
              VALUES (451,131,'BOLETA','PEND-1','TARJETA_CREDITO',67.80,12.20,80),
                     (452,132,'BOLETA','ENV-1','EFECTIVO',33.90,6.10,40);
            INSERT INTO v1_ensayo.pedido_detalles(pedido_id,producto_detalle_id,cantidad,precio_unitario,fecha_pedido)
              VALUES (132,1,2,20,'2025-12-31 23:59:00');
            INSERT INTO v1_ensayo.ventas_detalles(venta_id,producto_detalle_id,cantidad,precio_unitario,subtotal)
              VALUES (452,1,2,16.95,33.90);
        """
        verify = """
            INSERT INTO control_conversion VALUES
              ('sin detalles', IF((SELECT COUNT(*) FROM pedidos WHERE id IN (131,133)
                 AND historico_incompleto AND fecha_pedido IS NULL)=2,0,1)),
              ('pendiente', IF(EXISTS(SELECT 1 FROM ventas v JOIN pedidos p ON p.id=v.pedido_id
                 WHERE p.id=131 AND v.id=451 AND p.estado='PENDIENTE' AND v.metodo_pago IS NULL
                 AND v.fecha_acreditacion IS NULL),0,1)),
              ('sin venta', IF(EXISTS(SELECT 1 FROM pedidos WHERE id=133 AND estado='CANCELADO')
                 AND NOT EXISTS(SELECT 1 FROM ventas WHERE pedido_id=133),0,1)),
              ('claves independientes y fecha', IF(EXISTS(
                 SELECT 1 FROM ventas v JOIN ventas_detalles d ON d.venta_id=v.id
                 JOIN pedido_items i ON i.pedido_id=v.pedido_id
                 WHERE v.pedido_id=132 AND v.id=452 AND v.metodo_pago='EFECTIVO'
                 AND i.precio_unitario=20 AND i.fecha_pedido='2026-01-01 04:59:00'),0,1));
        """
        self.create("v1_casos")
        self.query("v1_casos", self.dump(SOURCE))
        self.create("h12_casos")
        self.query("h12_casos", self.dump(TARGET))
        self.convert(trial=trial, mutate=verify, cases=True)
        self.convert(mutate="UPDATE ventas_detalles SET subtotal=subtotal+0.01 WHERE venta_id=7;",
                     rejection="ERROR 3819", cases=True)
        check(self.query("h12_casos", "SELECT COUNT(*) FROM pedidos") == "0", "Rollback incompleto")
        check(self.query(SOURCE, "SELECT COUNT(*) FROM pedidos") == "30", "Caso sintético persistido")
        self.query("v1_casos", """
            UPDATE ventas SET serie_correlativo='DUPLICADA' WHERE id IN (1,2);
            UPDATE producto_detalles SET stock=-1 WHERE id=3;
            UPDATE pedido_detalles SET cantidad=cantidad+1 WHERE id=4;
        """)
        blocked = {row[3] for row in self.review("v1_casos") if row[0] == "BLOQUEO"}
        check({"SERIE_DUPLICADA", "VARIANTE_INVALIDA", "UNIDADES_NO_CUADRAN", "BRUTO_NO_CUADRA"} <= blocked,
              "El diagnóstico no detectó los registros inconsistentes")
        print("Casos de borde, controles previos y rechazo de un céntimo verificados")

    def run_all(self, output):
        print("Servidor temporal MySQL", self.query(None, "SELECT VERSION()"))
        self.create("v1_base")
        self.preflight("v1_base", "VACIA")
        self.query("v1_base", fixture())
        self.preflight("v1_base", "V1_CANDIDATA")
        self.recover("v1_base", SOURCE)
        self.preflight(SOURCE, "V1_CANDIDATA")
        findings = self.review()
        csv_file(output, "revision.csv", ["clase", "entidad", "id_v1", "motivo"], findings)
        check(not any(row[0] == "BLOQUEO" for row in findings), "Revisar revision.csv")
        self.create(TARGET)
        self.query(None, f"""
            CREATE USER 'app'@'localhost' IDENTIFIED BY '{self.app_pw}';
            CREATE USER 'migrador'@'localhost' IDENTIFIED BY '{self.mig_pw}';
            GRANT SELECT, INSERT, UPDATE, DELETE ON h12_destino.* TO 'app'@'localhost';
            GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, INDEX, ALTER, REFERENCES
                ON h12_destino.* TO 'migrador'@'localhost';
        """)
        self.boot(TARGET, migrate=True)
        self.preflight(TARGET, "CON_FLYWAY")
        print("Historial", self.query(TARGET,
              "SELECT GROUP_CONCAT(CONCAT(version, '=', checksum) ORDER BY installed_rank) FROM flyway_schema_history"))
        self.test_edges()
        self.convert()
        converted = self.dump(TARGET)
        self.convert(rejection="ERROR 3819")
        check(converted == self.dump(TARGET), "El segundo intento modificó el destino")
        check(self.comparable(self.dump("v1_base")) == self.comparable(self.dump(SOURCE)), "La copia de V1 cambió")
        self.recover(TARGET, "h12_restaurada")
        self.query(None, "GRANT SELECT, INSERT, UPDATE, DELETE ON h12_restaurada.* TO 'app'@'localhost';")
        self.boot("h12_restaurada", migrate=False)
        original = self.audit(TARGET)
        recovered = self.audit("h12_restaurada")
        check(original == recovered, "Los resultados de conciliación difieren tras restaurar")
        for name, (headers, rows) in recovered.items():
            csv_file(output, name, headers, rows)
        print("Conversión y restauración verificadas")

    def audit(self, db):
        rows = as_rows(self.query(db, read(OPS / "verificar_conciliacion.sql")))
        check(rows.pop(0) == ["0"], "Diferencias en claves o valores")
        check([r[1:] for r in rows if r[0] == "V1"] == [r[1:] for r in rows if r[0] == "DESTINO"],
              "Diferencias por estado y período")
        mapping = as_rows(self.query(db, read(HERE / "30_correspondencias.sql")))
        counts = [sum(r[0] == name for r in mapping) for name in TABLES]
        check(counts == [1, 9, 18, 14, 30, 32, 30, 32], "Cardinalidades distintas a la referencia")
        sums = self.query(db, """
            SELECT COUNT(*),COUNT(DISTINCT serie_correlativo),SUM(tipo_comprobante='BOLETA'),
               SUM(tipo_comprobante='FACTURA'),SUM(subtotal),SUM(igv),SUM(total),
               (SELECT SUM(total) FROM pedidos WHERE estado='PAGADO'),
               (SELECT SUM(subtotal) FROM pedido_items),(SELECT SUM(subtotal) FROM ventas_detalles)
            FROM ventas;
        """).split("\t")
        check(sums == ["30","30","19","11","2997.95","539.65","3537.60","3537.60","3537.60","2997.95"],
              "Totales distintos a la referencia")
        rounding = as_rows(self.query(db, """
            SELECT venta_id,id,precio_unitario,cantidad,subtotal,cantidad*precio_unitario-subtotal
            FROM ventas_detalles WHERE cantidad*precio_unitario<>subtotal ORDER BY venta_id;
        """))
        check([(row[0], Decimal(row[5])) for row in rounding] ==
              [("7", Decimal(".01")), ("8", Decimal("-.01")), ("20", Decimal("-.01"))],
              "Se alteró un redondeo histórico")
        stock = as_rows(self.query(db, """
            SELECT d.codigo,d.stock,t.stock,COALESCE(i.unidades,0),COALESCE(c.unidades,0)
            FROM v1_ensayo.producto_detalles d JOIN producto_detalles t ON t.id=d.id
            LEFT JOIN (SELECT producto_detalle_id,SUM(cantidad) unidades FROM pedido_items
                       GROUP BY producto_detalle_id) i ON i.producto_detalle_id=d.id
            LEFT JOIN (SELECT producto_detalle_id,SUM(cantidad) unidades FROM ventas_detalles
                       GROUP BY producto_detalle_id) c ON c.producto_detalle_id=d.id ORDER BY d.id;
        """))
        check(len(stock) == 14 and all(x[1] == x[2] and x[3] == x[4] for x in stock), "Stock o unidades por SKU")
        print(db, counts, sums, "stock", sum(int(x[1]) for x in stock),
              "unidades", sum(int(x[3]) for x in stock))
        return {
            "periodos.csv": (["fuente","estado","periodo","moneda","pedidos","ventas","bruto","base","igv","total_venta"],rows),
            "correspondencias.csv": (["tabla_v1","id_v1","tabla_destino","id_destino"],mapping),
            "redondeos.csv": (["venta","linea","precio_unitario","cantidad","subtotal_v1","diferencia"],rounding),
            "stock.csv": (["sku","stock_v1","stock_destino","unidades_pedido","unidades_contables"],stock)
        }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mysql-bin", type=Path, required=True, help="Carpeta bin de MySQL 8.4")
    parser.add_argument("--salida", type=Path, required=True, help="Directorio nuevo para los CSV")
    args = parser.parse_args()
    args.salida.mkdir(parents=True, exist_ok=False)
    with tempfile.TemporaryDirectory(prefix="lmll-h12-") as temp:
        db = Ensayo(args.mysql_bin.resolve(), Path(temp).resolve())
        with db.instance():
            db.run_all(args.salida)


if __name__ == "__main__":
    main()
