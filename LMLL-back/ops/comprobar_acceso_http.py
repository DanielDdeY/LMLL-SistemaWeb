"""Prueba HTTP local del lanzador de demo, con claves efímeras y sin peticiones a terceros."""
import http.cookiejar
import json
import os
from pathlib import Path
import secrets
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request

APP = Path(__file__).resolve().parents[1]
ORIGEN = "http://127.0.0.1:8080"


def comprobar(condicion, mensaje):
    if not condicion:
        raise RuntimeError(mensaje)


def navegador():
    jar = http.cookiejar.CookieJar()
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar)), jar


def solicitar(cliente, ruta, *, body=None, headers=None, metodo=None):
    datos = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(ORIGEN + ruta, data=datos,
                                 headers={"Content-Type": "application/json", **(headers or {})}, method=metodo)
    try:
        respuesta = cliente.open(req, timeout=8)
    except urllib.error.HTTPError as error:
        respuesta = error
    with respuesta:
        return respuesta.status, respuesta.read(), respuesta.headers


def prueba(claves):
    cliente, jar = navegador()
    for ruta in ("/", "/auth/login", "/auth/registro", "/admin/dashboard"):
        estado, contenido, _ = solicitar(cliente, ruta)
        comprobar(estado == 200 and b"<app-root>" in contenido, "Falta la interfaz Angular")
    for ruta in ("/ui/no-existe.js", "/img/no-existe.png"):
        estado, contenido, _ = solicitar(cliente, ruta)
        comprobar(estado == 404 and b"<app-root>" not in contenido, "Un recurso ausente recibió HTML Angular")

    estado, _, _ = solicitar(cliente, "/api/auth/csrf")
    comprobar(estado == 200, "No se pudo iniciar CSRF")
    csrf = lambda: next(c.value for c in jar if c.name == "XSRF-TOKEN")
    estado, _, _ = solicitar(cliente, "/api/auth/me")
    comprobar(estado == 401, "El visitante no debe obtener un perfil")
    cuerpo = {"username": "cliente@example.test", "password": claves["CLIENTE"]}
    estado, _, _ = solicitar(cliente, "/api/auth/login", body=cuerpo)
    comprobar(estado == 403, "El acceso requiere CSRF")
    estado, perfil, _ = solicitar(cliente, "/api/auth/login", body=cuerpo, headers={"X-XSRF-TOKEN": csrf()})
    comprobar(estado == 200 and json.loads(perfil)["rol"] == "ROLE_CLIENTE", "Falló el acceso del cliente")
    anterior = next(c.value for c in jar if c.name == "jwt_token")
    estado, _, _ = solicitar(cliente, "/auth/logout")
    comprobar(estado == 200, "Falta la confirmación de salida de V1")
    estado, _, _ = solicitar(cliente, "/api/auth/me")
    comprobar(estado == 200, "GET logout cambió la sesión")
    estado, _, _ = solicitar(cliente, "/api/auth/logout", metodo="POST", headers={"X-XSRF-TOKEN": csrf()})
    comprobar(estado == 204, "Falló la salida con CSRF renovado")
    estado, _, _ = solicitar(cliente, "/api/auth/logout", metodo="POST", headers={"X-XSRF-TOKEN": csrf()})
    comprobar(estado == 204, "Falló la salida repetida")
    estado, _, _ = solicitar(cliente, "/api/auth/me", headers={"Cookie": "jwt_token=" + anterior})
    comprobar(estado == 401, "La cookie retirada aún permite entrar")
    for rol, destino in (("ADMIN", "/admin/dashboard"), ("ALMACENERO", "/admin/dashboard")):
        browser, cookies = navegador()
        with browser.open(ORIGEN + "/legacy/auth/login", timeout=8) as res:
            import re
            html = res.read().decode()
            token = re.search('name="_csrf"[^>]*value="([^"]+)"', html).group(1)
        body = urllib.parse.urlencode({"username": rol.lower() + "@example.test", "password": claves[rol], "_csrf": token}).encode()
        with browser.open(ORIGEN + "/auth/login", body, timeout=8) as res:
            comprobar(res.status == 200 and res.url == ORIGEN + destino, "Acceso V1 incorrecto de " + rol)
    print("HTTP local correcto. API, CSRF, cookies renovadas, salida y tres cuentas comprobadas.")


def main():
    java_home = os.environ.get("JAVA_HOME", "")
    comprobar(java_home and (Path(java_home) / "bin/java.exe").is_file(), "Requiere JAVA_HOME con JDK 21 en Windows")
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 8080))
    claves = {rol: secrets.token_hex(24) for rol in ("ADMIN", "ALMACENERO", "CLIENTE")}
    entorno = {**os.environ, "MAVEN_ARGS": "-o",
               **{"DEMO_" + rol + "_PASSWORD": clave for rol, clave in claves.items()}}
    with tempfile.TemporaryDirectory(prefix="lmll-http-") as folder:
        log = Path(folder) / "arranque.log"
        with log.open("wb") as out:
            proceso = subprocess.Popen([str(Path(java_home) / "bin/java.exe"), "IniciarDemo.java"],
                                       cwd=APP, env=entorno, stdout=out, stderr=out)
            try:
                for _ in range(140):
                    comprobar(proceso.poll() is None, "Falló el lanzador de demo")
                    if "Started ProyectomdwebApplication" in log.read_text("utf-8", errors="replace"):
                        prueba(claves)
                        return
                    time.sleep(.5)
                raise TimeoutError("No terminó el arranque local")
            finally:
                if proceso.poll() is None:
                    subprocess.run(["taskkill.exe", "/PID", str(proceso.pid), "/T", "/F"], capture_output=True, check=True)
                proceso.wait(timeout=20)


if __name__ == "__main__":
    main()
