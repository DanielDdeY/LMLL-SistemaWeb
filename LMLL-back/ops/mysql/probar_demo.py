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
    # Aplicar V001-V007 mediante Flyway sin arrancar JPA con el esquema anterior.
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
                    .locations(System.getenv("ENSAYO_MIGRACIONES")).target("007").load().migrate();
            }
        }
        """, encoding="utf-8")
    entorno = dict(db.env, ENSAYO_URL=f"jdbc:mysql://127.0.0.1:{db.port}/{DB}?allowPublicKeyRetrieval=true&useSSL=false",
                   ENSAYO_CLAVE=db.mig_pw,
                   ENSAYO_MIGRACIONES="filesystem:" + (APP / "src/main/resources/db/migration").as_posix())
    java = Path(db.env["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    resultado = subprocess.run([str(java), "--class-path", str(libs / "*"), str(fuente)],
                               cwd=db.root, env=entorno, capture_output=True, timeout=90)
    check(resultado.returncode == 0, "Falló la preparación del esquema V007")
    db.query(DB, """
        INSERT INTO usuarios (id,nombre,email,password,rol,activo)
        VALUES (1,'Referencia previa','previo@example.test','CUENTA_DESHABILITADA','CLIENTE',false);
    """)
    db.query(DB, "INSERT INTO sesiones_usuario (id,usuario_id,creada_en,vence_en) VALUES ('sesion-anterior-de-prueba',1,UTC_TIMESTAMP(),DATE_ADD(UTC_TIMESTAMP(),INTERVAL 1 HOUR))")
    tablas = sorted(set(db.query(DB, "show tables").split()) - {"flyway_schema_history"})
    check(len(tablas) == 22, "El esquema V007 requiere 21 tablas")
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
              for t, valor in anterior.items()), "V008 alteró las tablas previas")
    check(historial_anterior == db.query(DB, "select version,checksum,success from flyway_schema_history where installed_rank<=7 order by installed_rank"),
          "V008 alteró el historial previo")
    db.query(DB, "delete from sesiones_usuario where usuario_id=1")
    db.query(DB, "delete from usuarios where id=1")
    print("Actualización V007 a V008 conserva los datos de las 22 tablas y sus siete checksums.")
    historial = db.query(DB, "select * from flyway_schema_history order by installed_rank")
    check(len(historial.split()) > 0 and db.query(DB, "select count(*) from flyway_schema_history where success=1") == "8",
          "Se esperaban ocho migraciones")
    db.boot(DB, migrate=False, profile="prod")
    check(historial == db.query(DB, "select * from flyway_schema_history order by installed_rank"),
          "Cambió el historial de Flyway")
    tablas = sorted(set(db.query(DB, "show tables").split()) - {"flyway_schema_history"})
    check(len(tablas) == 23, "Faltan tablas")
    check(all(db.query(DB, f"select count(*) from {t}") == "0" for t in tablas),
          "El perfil prod cargó datos")
    print("JAR sin muestra. Segundo arranque prod con las 23 tablas de negocio vacías.")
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
        resultado = subprocess.run([str(wrapper), "-o", "-B", "-ntp", "-Dtest=MysqlDemoIT,MysqlAccesoIT,MysqlRolesPropiedadIT,MysqlGoogleAccesoIT,MysqlInterfazIT", "-Dfrontend.skip=true", "test"],
                                   cwd=APP, env=entorno, capture_output=True, timeout=180)
        check(resultado.returncode == 0, "Falló Maven. Revisar target/surefire-reports de MysqlDemoIT")
        for clase, casos in (("MysqlDemoIT", 6), ("MysqlAccesoIT", 11), ("MysqlRolesPropiedadIT", 16), ("MysqlGoogleAccesoIT", 15), ("MysqlInterfazIT", 18)):
            informe = next((APP / "target/surefire-reports").glob("TEST-*." + clase + ".xml"))
            suite = ET.parse(informe).getroot()
            check(int(suite.get("tests")) == casos and all(suite.get(k) == "0" for k in ("skipped", "failures", "errors")),
                  "Pruebas incompletas de " + clase)
            print(clase, suite.get("tests"), "pruebas correctas")
        huella = {t: hashlib.sha256(db.query(DB, f"select * from {t} order by id").encode()).digest() for t in tablas}
        check(anterior is None or huella == anterior, "La segunda carga cambió datos")
        anterior = huella
    print("Las 23 tablas conservan las mismas filas y valores tras la segunda carga.")


def probar_alta_inicial(db):
    esquema = "lmll_alta_qa"
    db.create(esquema)
    db.query(None, f"""
        GRANT SELECT, INSERT, UPDATE, DELETE ON {esquema}.* TO 'app'@'localhost';
        GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, INDEX, ALTER, REFERENCES
            ON {esquema}.* TO 'migrador'@'localhost';
    """)
    db.boot(esquema, migrate=True)
    entorno = dict(db.env, DB_URL=f"jdbc:mysql://127.0.0.1:{db.port}/{esquema}?allowPublicKeyRetrieval=true&useSSL=false",
                   DB_USERNAME="app", DB_PASSWORD=db.app_pw, JWT_SECRET=secrets.token_hex(32),
                   PAYU_ENV="disabled", DEMO_DATA_ENABLED="false")
    for key in ("HOME", "LOCALAPPDATA", "APPDATA", "PATHEXT", "PROCESSOR_ARCHITECTURE", "PSModulePath"):
        if key in os.environ:
            entorno[key] = os.environ[key]
    wrapper = APP / ("mvnw.cmd" if os.name == "nt" else "mvnw")
    resultado = subprocess.run([str(wrapper), "-o", "-B", "-ntp", "-Dtest=MysqlAltaAdminIT", "-Dfrontend.skip=true", "test"],
                               cwd=APP, env=entorno, capture_output=True, timeout=180)
    check(resultado.returncode == 0, "Falló MysqlAltaAdminIT. Revisar el informe JUnit")
    informe = next((APP / "target/surefire-reports").glob("TEST-*.MysqlAltaAdminIT.xml"))
    suite = ET.parse(informe).getroot()
    check(suite.get("tests") == "4" and all(suite.get(k) == "0" for k in ("failures", "errors", "skipped")),
          "Prueba de alta inicial incompleta")
    print("MysqlAltaAdminIT 4 pruebas correctas, incluida concurrencia.")
    java = Path(db.env["JAVA_HOME"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    clave = secrets.token_hex(24)
    comando = dict(entorno, SPRING_PROFILES_ACTIVE="dev", SPRING_MAIN_WEB_APPLICATION_TYPE="none",
                   INIT_ADMIN_ENABLED="true", INIT_ADMIN_NOMBRE="Inicial de prueba",
                   INIT_ADMIN_EMAIL="inicial@example.test", INIT_ADMIN_PASSWORD=clave)
    for intento in (1, 2):
        resultado = subprocess.run([str(java), "-jar", str(APP / "target/proyectomdweb-0.0.1-SNAPSHOT.jar")],
                                   cwd=db.root, env=comando, capture_output=True, timeout=60)
        (db.root / ("alta-" + str(intento) + ".log")).write_bytes(resultado.stdout + resultado.stderr)
        check((resultado.returncode == 0) == (intento == 1), "Resultado incorrecto del comando de alta inicial")
    check(db.query(esquema, "select count(*) from usuarios where rol='ADMIN'") == "1", "Se esperaba un solo administrador")
    check(db.query(esquema, "select count(*) from alta_admin_control where administrador_id is not null") == "1",
          "Falta el cierre persistente del alta inicial")
    print("Comando real sin servidor web correcto. Primer uso aceptado y segundo rechazado.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--mysql-bin", type=Path, required=True)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix="lmll-h13-") as root:
        db = Ensayo(args.mysql_bin.resolve(), Path(root).resolve())
        with db.instance():
            probar(db, preparar(db))
            probar_alta_inicial(db)


if __name__ == "__main__":
    main()
