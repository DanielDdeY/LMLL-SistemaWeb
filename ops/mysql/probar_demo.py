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
    db.boot(DB, migrate=True)
    historial = db.query(DB, "select * from flyway_schema_history order by installed_rank")
    check(len(historial.split()) > 0 and db.query(DB, "select count(*) from flyway_schema_history where success=1") == "6",
          "Se esperaban seis migraciones")
    db.boot(DB, migrate=False, profile="prod")
    check(historial == db.query(DB, "select * from flyway_schema_history order by installed_rank"),
          "Cambió el historial de Flyway")
    tablas = sorted(set(db.query(DB, "show tables").split()) - {"flyway_schema_history"})
    check(len(tablas) == 21, "Faltan tablas")
    check(all(db.query(DB, f"select count(*) from {t}") == "0" for t in tablas),
          "El perfil prod cargó datos")
    print("JAR sin muestra. Segundo arranque prod con las 21 tablas de negocio vacías.")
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
        resultado = subprocess.run([str(wrapper), "-o", "-B", "-ntp", "-Dtest=MysqlDemoIT", "test"],
                                   cwd=APP, env=entorno, capture_output=True, timeout=180)
        check(resultado.returncode == 0, "Falló Maven. Revisar target/surefire-reports de MysqlDemoIT")
        informe = next((APP / "target/surefire-reports").glob("TEST-*.MysqlDemoIT.xml"))
        suite = ET.parse(informe).getroot()
        check(int(suite.get("tests")) >= 6 and all(suite.get(k) == "0" for k in ("skipped", "failures", "errors")),
              "Pruebas incompletas")
        print(suite.get("tests"), "pruebas correctas")
        huella = {t: hashlib.sha256(db.query(DB, f"select * from {t} order by id").encode()).digest() for t in tablas}
        check(anterior is None or huella == anterior, "La segunda carga cambió datos")
        anterior = huella
    print("Las 21 tablas conservan las mismas filas y valores tras la segunda carga.")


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
