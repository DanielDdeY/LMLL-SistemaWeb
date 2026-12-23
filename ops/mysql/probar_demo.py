"""Comprueba el JAR y ejecuta dos cargas en un MySQL 8.4 desechable de bucle local."""
import argparse
import hashlib
import os
from pathlib import Path
import secrets
import subprocess
import tempfile
import zipfile
import xml.etree.ElementTree as ET

from importar_v1.ensayar import APP, Ensayo, check

DB = "lmll_demo"


def preparar_version_anterior(db, jar):
    # Aplicar V001-V006 mediante Flyway sin arrancar JPA con el esquema anterior.
    libs = db.root / "flyway-libs"
    libs.mkdir()
    with zipfile.ZipFile(jar) as z:
        for ruta in z.namelist():
            if ruta.startswith("BOOT-INF/lib/") and ruta.endswith(".jar"):
                (libs / Path(ruta).name).write_bytes(z.read(ruta))
    fuente = db.root / "Preparar.java"
    fuente.write_text("""
        import org.flywaydb.core.Flyway;
        class Preparar {
            public static void main(String[] args) {
                Flyway.configure().dataSource(System.getenv("ENSAYO_URL"), "migrador", System.getenv("ENSAYO_CLAVE"))
                    .locations(System.getenv("ENSAYO_MIGRACIONES")).target("006").load().migrate();
            }
        }
        """, encoding="utf-8")
    entorno = dict(db.env, ENSAYO_URL=f"jdbc:mysql://127.0.0.1:{db.port}/{DB}?allowPublicKeyRetrieval=true&useSSL=false",
                   ENSAYO_CLAVE=db.mig_pw,
                   ENSAYO_MIGRACIONES="filesystem:" + (APP / "src/main/resources/db/migration").as_posix())
    java = Path(db.env["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    resultado = subprocess.run([str(java), "--class-path", str(libs / "*"), str(fuente)],
                               cwd=db.root, env=entorno, capture_output=True, timeout=90)
    check(resultado.returncode == 0, "Falló la preparación del esquema V006")
    db.query(DB, """
        INSERT INTO usuarios (id,nombre,email,password,rol,activo)
        VALUES (1,'Referencia previa','previo@example.test','CUENTA_DESHABILITADA','CLIENTE',false);
    """)
    tablas = sorted(set(db.query(DB, "show tables").split()) - {"flyway_schema_history"})
    check(len(tablas) == 21, "El esquema V006 requiere 21 tablas")
    huella = {t: hashlib.sha256(db.query(DB, f"select * from {t} order by id").encode()).digest() for t in tablas}
    historial = db.query(DB, "select version,checksum,success from flyway_schema_history order by installed_rank")
    return huella, historial


def preparar(db):
    jar = APP / "target/proyectomdweb-0.0.1-SNAPSHOT.jar"
    with zipfile.ZipFile(jar) as z:
        demo = APP / "src/test/resources"
        for archivo in demo.rglob("*"):
            if archivo.is_file():
                check("BOOT-INF/classes/" + archivo.relative_to(demo).as_posix() not in z.namelist(),
                      "Recurso de prueba en el JAR")
        check(not any("/demo/" in ruta for ruta in z.namelist()), "Clases de demo en el JAR")
    db.create(DB)
    db.query(None, f"""
        CREATE USER 'app'@'localhost' IDENTIFIED BY '{db.app_pw}';
        CREATE USER 'migrador'@'localhost' IDENTIFIED BY '{db.mig_pw}';
        GRANT SELECT, INSERT, UPDATE, DELETE ON lmll_demo.* TO 'app'@'localhost';
        GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, INDEX, ALTER, REFERENCES
            ON lmll_demo.* TO 'migrador'@'localhost';
    """)
    print("MySQL", db.query(DB, "select version()"))
    anterior, historial_anterior = preparar_version_anterior(db, jar)
    db.boot(DB, migrate=True)
    check(all(hashlib.sha256(db.query(DB, f"select * from {t} order by id").encode()).digest() == valor
              for t, valor in anterior.items()), "V007 alteró las tablas previas")
    check(historial_anterior == db.query(DB, "select version,checksum,success from flyway_schema_history where version<>'007' order by installed_rank"),
          "V007 alteró el historial previo")
    check(db.query(DB, "select count(*) from sesiones_usuario") == "0", "Sesiones de prueba inesperadas")
    db.query(DB, "delete from usuarios where id=1")
    print("Actualización V006 a V007 conserva los datos de las 21 tablas y sus seis checksums.")
    historial = db.query(DB, "select * from flyway_schema_history order by installed_rank")
    check(len(historial.split()) > 0 and db.query(DB, "select count(*) from flyway_schema_history where success=1") == "7",
          "Se esperaban siete migraciones")
    db.boot(DB, migrate=False, profile="prod")
    check(historial == db.query(DB, "select * from flyway_schema_history order by installed_rank"),
          "Cambió el historial de Flyway")
    tablas = sorted(set(db.query(DB, "show tables").split()) - {"flyway_schema_history"})
    check(len(tablas) == 22, "Faltan tablas")
    check(all(db.query(DB, f"select count(*) from {t}") == "0" for t in tablas),
          "El perfil prod cargó datos")
    print("JAR sin muestra. Segundo arranque prod con las 22 tablas de negocio vacías.")
    return tablas


def probar(db, tablas):
    entorno = dict(db.env, DEMO_DATA_ENABLED="true", DEMO_MYSQL_PASSWORD=db.app_pw,
                   DEMO_MYSQL_URL=f"jdbc:mysql://127.0.0.1:{db.port}/{DB}?allowPublicKeyRetrieval=true&useSSL=false")
    for rol in ("ADMIN", "ALMACENERO", "CLIENTE"):
        entorno[f"DEMO_{rol}_PASSWORD"] = secrets.token_hex(24)
    for key in ("HOME", "LOCALAPPDATA", "APPDATA", "PATHEXT", "PROCESSOR_ARCHITECTURE", "PSModulePath"):
        if key in os.environ:
            entorno[key] = os.environ[key]
    wrapper = APP / ("mvnw.cmd" if os.name == "nt" else "mvnw")
    anterior = None
    for intento in (1, 2):
        print("Arranque demo", intento, flush=True)
        resultado = subprocess.run([str(wrapper), "-o", "-B", "-ntp", "-Dtest=MysqlDemoIT,MysqlAccesoIT", "test"],
                                   cwd=APP, env=entorno, capture_output=True, timeout=180)
        check(resultado.returncode == 0, "Falló Maven. Revisar target/surefire-reports de MysqlDemoIT")
        for clase, casos in (("MysqlDemoIT", 6), ("MysqlAccesoIT", 11)):
            informe = next((APP / "target/surefire-reports").glob("TEST-*." + clase + ".xml"))
            suite = ET.parse(informe).getroot()
            check(int(suite.get("tests")) == casos and all(suite.get(k) == "0" for k in ("skipped", "failures", "errors")),
                  "Pruebas incompletas de " + clase)
            print(clase, suite.get("tests"), "pruebas correctas")
        huella = {t: hashlib.sha256(db.query(DB, f"select * from {t} order by id").encode()).digest() for t in tablas}
        check(anterior is None or huella == anterior, "La segunda carga cambió datos")
        anterior = huella
    print("Las 22 tablas conservan las mismas filas y valores tras la segunda carga.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--mysql-bin", type=Path, required=True)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix="lmll-h13-") as root:
        db = Ensayo(args.mysql_bin.resolve(), Path(root).resolve())
        with db.instance():
            probar(db, preparar(db))


if __name__ == "__main__":
    main()
