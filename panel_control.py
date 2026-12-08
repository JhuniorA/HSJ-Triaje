from __future__ import annotations

import json
import os
import queue
import shutil
import socket
import subprocess
import sys
import threading
import time
import traceback
import urllib.error
import urllib.request
import webbrowser
from pathlib import Path
from typing import Callable

import tkinter as tk
from dotenv import dotenv_values
from tkinter import messagebox, scrolledtext, ttk


ROOT = Path(__file__).resolve().parent
AI_URL = "http://127.0.0.1:5001"
WEB_URL = "http://127.0.0.1:8080"
MODEL_TEST_MESSAGE = "Tengo fiebre alta y escalofrios desde anoche"
NAVY = "#10243a"
GOLD = "#d5a63c"
BACKGROUND = "#f3f5f8"
GREEN = "#24845a"
RED = "#bf3f45"
GRAY = "#657387"


class HospitalControlPanel:
    def __init__(self, window: tk.Tk) -> None:
        self.window = window
        self.window.title("Hospital San Jose | Panel de control")
        self.window.geometry("900x690")
        self.window.minsize(760, 600)
        self.window.configure(bg=BACKGROUND)

        self.events: queue.Queue[tuple[str, object]] = queue.Queue()
        self.monitor_stop = threading.Event()
        self.processes: dict[str, subprocess.Popen[str] | None] = {
            "IA": None,
            "Spring": None,
        }
        self.mysql_service_started: str | None = None
        self.action_busy = False
        self.closing_after_stop = False
        self.python_exe = self._find_python()
        self.status_values = {
            "MySQL": tk.StringVar(value="COMPROBANDO"),
            "IA": tk.StringVar(value="COMPROBANDO"),
            "Spring Boot": tk.StringVar(value="COMPROBANDO"),
        }
        self.status_labels: dict[str, tk.Label] = {}
        self.action_buttons: list[tk.Button] = []

        self._build_interface()
        self.window.protocol("WM_DELETE_WINDOW", self._on_close)
        self.window.after(150, self._drain_events)
        threading.Thread(target=self._monitor_services, daemon=True).start()
        self.window.after(350, self.start_all)

    def _find_python(self) -> Path:
        for candidate in (
            ROOT / ".venv" / "Scripts" / "python.exe",
            ROOT / "venv" / "Scripts" / "python.exe",
        ):
            if candidate.is_file():
                return candidate

        current = Path(sys.executable)
        if current.is_file() and current.name.lower() in {"python.exe", "pythonw.exe"}:
            return current.with_name("python.exe")

        python = shutil.which("python")
        if python:
            return Path(python)
        raise FileNotFoundError("No se encontro Python en .venv, venv ni en PATH.")

    def _build_interface(self) -> None:
        style = ttk.Style(self.window)
        style.theme_use("clam")
        style.configure("Panel.TFrame", background=BACKGROUND)
        style.configure("Card.TFrame", background="white")
        style.configure(
            "Title.TLabel",
            background=NAVY,
            foreground="white",
            font=("Segoe UI", 19, "bold"),
        )
        style.configure(
            "Subtitle.TLabel",
            background=NAVY,
            foreground="#dbe4ef",
            font=("Segoe UI", 10),
        )

        header = tk.Frame(self.window, bg=NAVY, padx=26, pady=20)
        header.pack(fill="x")
        ttk.Label(
            header,
            text="HOSPITAL SAN JOSE",
            style="Title.TLabel",
        ).pack(anchor="w")
        ttk.Label(
            header,
            text="Panel local de servicios y modelo de triaje",
            style="Subtitle.TLabel",
        ).pack(anchor="w", pady=(3, 0))

        content = ttk.Frame(self.window, style="Panel.TFrame", padding=(22, 18))
        content.pack(fill="both", expand=True)

        status_heading = tk.Label(
            content,
            text="ESTADO DE LOS SERVICIOS",
            bg=BACKGROUND,
            fg=NAVY,
            font=("Segoe UI", 10, "bold"),
        )
        status_heading.pack(anchor="w", pady=(0, 9))

        cards = ttk.Frame(content, style="Panel.TFrame")
        cards.pack(fill="x", pady=(0, 17))
        for column, (name, detail) in enumerate(
            (
                ("MySQL", "127.0.0.1 : 3306"),
                ("IA", "127.0.0.1 : 5001 /health"),
                ("Spring Boot", "127.0.0.1 : 8080"),
            )
        ):
            card = tk.Frame(cards, bg="white", padx=16, pady=13, highlightthickness=1,
                            highlightbackground="#dce2e9")
            card.grid(row=0, column=column, sticky="nsew", padx=(0 if column == 0 else 8, 0))
            cards.columnconfigure(column, weight=1)
            tk.Label(
                card,
                text=name,
                bg="white",
                fg=NAVY,
                font=("Segoe UI", 11, "bold"),
            ).pack(anchor="w")
            tk.Label(
                card,
                text=detail,
                bg="white",
                fg=GRAY,
                font=("Segoe UI", 9),
            ).pack(anchor="w", pady=(2, 9))
            status = tk.Label(
                card,
                textvariable=self.status_values[name],
                bg="white",
                fg=GRAY,
                font=("Segoe UI", 10, "bold"),
            )
            status.pack(anchor="w")
            self.status_labels[name] = status

        controls_heading = tk.Label(
            content,
            text="CONTROLES",
            bg=BACKGROUND,
            fg=NAVY,
            font=("Segoe UI", 10, "bold"),
        )
        controls_heading.pack(anchor="w", pady=(0, 9))

        controls = tk.Frame(content, bg=BACKGROUND)
        controls.pack(fill="x", pady=(0, 16))
        self._add_button(controls, "Iniciar Todo", self.start_all, NAVY, 0)
        self._add_button(controls, "Detener Todo", self.stop_all, "#596779", 1)
        self._add_button(controls, "Reiniciar Servicio IA", self.restart_ai, "#345b7e", 2)
        self._add_button(
            controls,
            "Abrir Web",
            lambda: webbrowser.open(WEB_URL),
            "#345b7e",
            3,
            tracked=False,
        )
        self._add_button(
            controls,
            "REENTRENAR MODELO",
            self.retrain_model,
            GOLD,
            4,
            foreground=NAVY,
        )

        log_heading = tk.Label(
            content,
            text="REGISTRO DE ACTIVIDAD",
            bg=BACKGROUND,
            fg=NAVY,
            font=("Segoe UI", 10, "bold"),
        )
        log_heading.pack(anchor="w", pady=(0, 8))

        self.log_view = scrolledtext.ScrolledText(
            content,
            height=15,
            wrap="word",
            bg="#111c29",
            fg="#e7edf4",
            insertbackground="white",
            relief="flat",
            font=("Consolas", 9),
            padx=11,
            pady=9,
            state="disabled",
        )
        self.log_view.pack(fill="both", expand=True)
        self._log("Panel iniciado. Comprobando servicios...")

    def _add_button(
        self,
        parent: tk.Widget,
        label: str,
        command: Callable[[], None],
        color: str,
        column: int,
        *,
        foreground: str = "white",
        tracked: bool = True,
    ) -> None:
        button = tk.Button(
            parent,
            text=label,
            command=command,
            bg=color,
            fg=foreground,
            activebackground=color,
            activeforeground=foreground,
            relief="flat",
            borderwidth=0,
            padx=12,
            pady=10,
            font=("Segoe UI", 9, "bold"),
            cursor="hand2",
        )
        button.grid(row=0, column=column, sticky="ew", padx=(0 if column == 0 else 6, 0))
        parent.columnconfigure(column, weight=1)
        if tracked:
            self.action_buttons.append(button)

    def _log(self, message: str) -> None:
        timestamp = time.strftime("%H:%M:%S")
        self.events.put(("log", f"[{timestamp}] {message}"))

    def _run_action(self, name: str, action: Callable[[], None]) -> None:
        if self.action_busy:
            self._log("Espera a que termine la operacion actual.")
            return
        self.action_busy = True
        self._set_buttons_enabled(False)
        self._log(f"Iniciando: {name}.")

        def worker() -> None:
            try:
                action()
                self._log(f"Finalizado: {name}.")
            except Exception:
                self._log(f"[ERROR] {name} fallo:\n{traceback.format_exc().rstrip()}")
            finally:
                self.events.put(("action_done", None))

        threading.Thread(target=worker, daemon=True).start()

    def _set_buttons_enabled(self, enabled: bool) -> None:
        state = "normal" if enabled else "disabled"
        for button in self.action_buttons:
            button.configure(state=state)

    def _drain_events(self) -> None:
        while True:
            try:
                kind, payload = self.events.get_nowait()
            except queue.Empty:
                break

            if kind == "log":
                self.log_view.configure(state="normal")
                self.log_view.insert("end", f"{payload}\n")
                self.log_view.see("end")
                self.log_view.configure(state="disabled")
            elif kind == "status":
                service, status = str(payload).split("|", 1)
                self.status_values[service].set(status)
                color = GREEN if status == "ACTIVO" else RED if status == "ERROR" else GRAY
                self.status_labels[service].configure(fg=color)
            elif kind == "process_exit":
                service, pid, return_code = payload  # type: ignore[misc]
                process = self.processes.get(str(service))
                if process is not None and process.pid == pid:
                    self.processes[str(service)] = None
                self._log(f"[{service}] proceso finalizado con codigo {return_code}.")
            elif kind == "action_done":
                self.action_busy = False
                self._set_buttons_enabled(True)
                if self.closing_after_stop:
                    self.monitor_stop.set()
                    self.window.destroy()

        self.window.after(150, self._drain_events)

    def _monitor_services(self) -> None:
        probes = (
            ("MySQL", self._mysql_status),
            ("IA", self._ai_status),
            ("Spring Boot", self._spring_status),
        )
        for label, probe in probes:
            threading.Thread(
                target=self._monitor_one_service,
                args=(label, probe),
                daemon=True,
            ).start()

    def _monitor_one_service(self, label: str, probe: Callable[[], str]) -> None:
        while not self.monitor_stop.is_set():
            try:
                status = probe()
            except Exception as exc:
                self._log(f"[ERROR] No se pudo comprobar {label}: {exc}")
                status = "ERROR"
            self.events.put(("status", f"{label}|{status}"))
            self.monitor_stop.wait(3)

    @staticmethod
    def _port_open(port: int, timeout: float = 1.0) -> bool:
        try:
            with socket.create_connection(("127.0.0.1", port), timeout=timeout):
                return True
        except OSError:
            return False

    def _mysql_status(self) -> str:
        return "ACTIVO" if self._port_open(3306) else "DETENIDO"

    def _ai_status(self) -> str:
        if not self._port_open(5001):
            return "DETENIDO"
        try:
            with urllib.request.urlopen(f"{AI_URL}/health", timeout=2) as response:
                body = json.loads(response.read().decode("utf-8"))
                return "ACTIVO" if response.status == 200 and body.get("status") == "ok" else "ERROR"
        except (urllib.error.URLError, TimeoutError, ValueError):
            return "ERROR"

    def _spring_status(self) -> str:
        if not self._port_open(8080):
            return "DETENIDO"
        try:
            with urllib.request.urlopen(WEB_URL, timeout=2) as response:
                return "ACTIVO" if response.status < 500 else "ERROR"
        except urllib.error.HTTPError as exc:
            return "ACTIVO" if exc.code < 500 else "ERROR"
        except (urllib.error.URLError, TimeoutError):
            return "ERROR"

    def _load_ai_config(self) -> tuple[str, str]:
        python_config = dotenv_values(ROOT / ".env")
        spring_config = dotenv_values(ROOT / "backend-spring" / ".env")
        python_token = str(python_config.get("AI_SERVICE_TOKEN") or "").strip()
        spring_token = str(spring_config.get("AI_SERVICE_TOKEN") or "").strip()
        python_url = str(python_config.get("AI_SERVICE_BASE_URL") or "").strip().rstrip("/")
        spring_url = str(spring_config.get("AI_SERVICE_BASE_URL") or "").strip().rstrip("/")
        if not python_token or not spring_token:
            raise RuntimeError("AI_SERVICE_TOKEN debe estar configurado en los dos archivos .env.")
        if python_token != spring_token:
            raise RuntimeError("El token de IA no coincide entre los dos archivos .env.")
        if python_url != AI_URL or spring_url != AI_URL:
            raise RuntimeError("AI_SERVICE_BASE_URL debe apuntar a http://127.0.0.1:5001 en ambos .env.")
        return python_token, AI_URL

    def _service_environment(self) -> dict[str, str]:
        token, base_url = self._load_ai_config()
        environment = os.environ.copy()
        environment.update(
            {
                "AI_SERVICE_TOKEN": token,
                "AI_SERVICE_BASE_URL": base_url,
                "AI_SERVICE_HOST": "127.0.0.1",
                "AI_SERVICE_PORT": "5001",
                "PYTHONUNBUFFERED": "1",
            }
        )
        return environment

    def _start_mysql(self) -> bool:
        if self._port_open(3306):
            self._log("MySQL ya esta activo en 127.0.0.1:3306.")
            return True

        self._log("MySQL esta detenido; buscando un servicio MySQL/MariaDB...")
        script = (
            "$service = Get-Service -ErrorAction SilentlyContinue | "
            "Where-Object { $_.Name -match '^(MySQL|MariaDB)' -or "
            "$_.DisplayName -match '(?i)(MySQL|MariaDB)' } | Select-Object -First 1; "
            "if ($null -eq $service) { Write-Error 'No se encontro servicio MySQL/MariaDB'; exit 2 }; "
            "if ($service.Status -eq 'Running') { Write-Output ('RUNNING:' + $service.Name); exit 0 }; "
            "try { Start-Service -Name $service.Name -ErrorAction Stop; "
            "Write-Output ('STARTED:' + $service.Name); exit 0 } "
            "catch { Write-Error $_.Exception.Message; exit 1 }"
        )
        result = subprocess.run(
            ["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", script],
            capture_output=True,
            text=True,
            timeout=20,
            check=False,
        )
        output = result.stdout.strip()
        if result.returncode != 0:
            self._log(f"[ERROR] No se pudo iniciar MySQL: {result.stderr.strip() or output}")
            return False
        if output.startswith("STARTED:"):
            self.mysql_service_started = output.partition(":")[2]
            self._log(f"Servicio MySQL iniciado: {self.mysql_service_started}.")
        elif output.startswith("RUNNING:"):
            self._log("El servicio MySQL ya estaba iniciado.")

        for _ in range(25):
            if self._port_open(3306):
                self._log("MySQL responde en el puerto 3306.")
                return True
            time.sleep(1)
        self._log("[ERROR] El servicio MySQL no abrio el puerto 3306.")
        return False

    def _spawn(
        self,
        name: str,
        command: list[str],
        working_directory: Path,
        environment: dict[str, str],
    ) -> subprocess.Popen[str]:
        process = subprocess.Popen(
            command,
            cwd=working_directory,
            env=environment,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding="utf-8",
            errors="replace",
            bufsize=1,
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
        self.processes[name] = process
        threading.Thread(target=self._read_process_output, args=(name, process), daemon=True).start()
        return process

    def _read_process_output(self, name: str, process: subprocess.Popen[str]) -> None:
        if process.stdout is not None:
            for line in process.stdout:
                self._log(f"[{name}] {line.rstrip()}")
        return_code = process.wait()
        self.events.put(("process_exit", (name, process.pid, return_code)))

    def _start_ai(self) -> None:
        status = self._ai_status()
        if status == "ACTIVO":
            self._log("Microservicio IA ya responde en /health.")
            return
        if self._port_open(5001):
            raise RuntimeError("El puerto 5001 esta ocupado por un servicio que no supera /health.")

        process = self._spawn(
            "IA",
            [str(self.python_exe), "-u", str(ROOT / "ai_service.py")],
            ROOT,
            self._service_environment(),
        )
        self._log(f"Iniciando IA con {self.python_exe}.")
        if not self._wait_for_service("IA", 50):
            self._stop_process("IA")
            raise RuntimeError(f"El microservicio IA no respondio en /health (PID {process.pid}).")
        self._log("Microservicio IA listo en http://127.0.0.1:5001/health.")

    def _start_spring(self) -> None:
        status = self._spring_status()
        if status == "ACTIVO":
            self._log("Spring Boot ya responde en el puerto 8080.")
            return
        if self._port_open(8080):
            raise RuntimeError("El puerto 8080 esta ocupado pero Spring Boot devuelve un error.")

        backend = ROOT / "backend-spring"
        wrapper = backend / "mvnw.cmd"
        if wrapper.is_file():
            command_line = f'"{wrapper}" spring-boot:run'
        else:
            if not (shutil.which("mvn") or shutil.which("mvn.cmd")):
                raise FileNotFoundError("No existe mvnw.cmd y Maven no esta disponible en PATH.")
            command_line = "mvn spring-boot:run"

        self._spawn(
            "Spring",
            [os.environ.get("COMSPEC", "cmd.exe"), "/d", "/c", command_line],
            backend,
            self._service_environment(),
        )
        self._log(f"Iniciando Spring Boot en {WEB_URL}.")
        if not self._wait_for_service("Spring Boot", 120):
            process = self.processes.get("Spring")
            pid = process.pid if process else "desconocido"
            self._stop_process("Spring")
            raise RuntimeError(f"Spring Boot no respondio en el puerto 8080 (PID {pid}).")
        self._log(f"Spring Boot listo en {WEB_URL}.")

    def _wait_for_service(self, name: str, seconds: int) -> bool:
        probe = self._ai_status if name == "IA" else self._spring_status
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            if probe() == "ACTIVO":
                return True
            process = self.processes.get(name)
            if process is not None and process.poll() is not None:
                return False
            time.sleep(0.5)
        return False

    def _start_all(self) -> None:
        self._load_ai_config()
        if not self._start_mysql():
            self._log("[AVISO] Se intentara iniciar IA y Spring aunque MySQL no responda.")
        self._start_ai()
        self._start_spring()

    def start_all(self) -> None:
        self._run_action("Iniciar Todo", self._start_all)

    def _stop_process(self, name: str) -> None:
        process = self.processes.get(name)
        if process is None:
            return
        if process.poll() is not None:
            self.processes[name] = None
            return

        if name == "Spring":
            result = subprocess.run(
                ["taskkill.exe", "/PID", str(process.pid), "/T", "/F"],
                capture_output=True,
                text=True,
                timeout=15,
                check=False,
            )
            if result.returncode != 0 and process.poll() is None:
                raise RuntimeError(result.stderr.strip() or "No se pudo detener el proceso Spring.")
        else:
            process.terminate()
            try:
                process.wait(timeout=8)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait(timeout=5)

        self.processes[name] = None
        self._log(f"Servicio {name} detenido.")

    def _stop_spring(self, *, allow_project_process: bool) -> None:
        process = self.processes.get("Spring")
        if process is not None and process.poll() is None:
            self._stop_process("Spring")
            return
        if not self._port_open(8080) or not allow_project_process:
            return

        expected_backend = str((ROOT / "backend-spring").resolve()).replace("'", "''")
        script = (
            f"$expected = '{expected_backend}'; "
            "$ids = @(Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | "
            "Select-Object -ExpandProperty OwningProcess -Unique); "
            "$matches = @(); foreach ($id in $ids) { "
            "$p = Get-CimInstance Win32_Process -Filter ('ProcessId = ' + $id) -ErrorAction SilentlyContinue; "
            "if ($p -and $p.CommandLine -and "
            "$p.CommandLine.IndexOf($expected, [StringComparison]::OrdinalIgnoreCase) -ge 0) { "
            "$matches += [int]$id } }; "
            "if ($matches.Count -ne 1) { Write-Error 'No se identifico un unico Spring Boot del proyecto en el puerto 8080'; exit 3 }; "
            "Write-Output ('PID:' + $matches[0])"
        )
        result = subprocess.run(
            ["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", script],
            capture_output=True,
            text=True,
            timeout=20,
            check=False,
        )
        pid_text = result.stdout.strip()
        if result.returncode != 0 or not pid_text.startswith("PID:"):
            raise RuntimeError(result.stderr.strip() or "No se identifico el Spring Boot de este proyecto.")

        pid = pid_text.partition(":")[2]
        stopped = subprocess.run(
            ["taskkill.exe", "/PID", pid, "/T", "/F"],
            capture_output=True,
            text=True,
            timeout=15,
            check=False,
        )
        if stopped.returncode != 0:
            raise RuntimeError(stopped.stderr.strip() or f"No se pudo detener Spring Boot (PID {pid}).")
        self._log(f"Spring Boot del proyecto detenido (PID {pid}).")
        for _ in range(20):
            if not self._port_open(8080):
                return
            time.sleep(0.25)
        raise RuntimeError("El puerto 8080 sigue ocupado despues de detener Spring Boot.")

    def _stop_external_project_ai(self) -> None:
        if not self._port_open(5001):
            return
        expected_script = str((ROOT / "ai_service.py").resolve()).replace("'", "''")
        script = (
            f"$expected = '{expected_script}'; "
            "$ids = @(Get-NetTCPConnection -LocalPort 5001 -State Listen -ErrorAction SilentlyContinue | "
            "Select-Object -ExpandProperty OwningProcess -Unique); "
            "$matches = @(); foreach ($id in $ids) { "
            "$p = Get-CimInstance Win32_Process -Filter ('ProcessId = ' + $id) -ErrorAction SilentlyContinue; "
            "if ($p -and $p.CommandLine -and "
            "$p.CommandLine.IndexOf($expected, [StringComparison]::OrdinalIgnoreCase) -ge 0) { "
            "$matches += [int]$id } }; "
            "if ($matches.Count -ne 1) { Write-Error 'No se identifico un unico ai_service.py del proyecto en el puerto 5001'; exit 3 }; "
            "Stop-Process -Id $matches[0] -Force -ErrorAction Stop; "
            "Write-Output ('DETENIDO:' + $matches[0])"
        )
        result = subprocess.run(
            ["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", script],
            capture_output=True,
            text=True,
            timeout=20,
            check=False,
        )
        if result.returncode != 0:
            raise RuntimeError(result.stderr.strip() or "No se detuvo el servicio IA externo.")
        self._log("Servicio IA del proyecto detenido para reiniciarlo.")
        for _ in range(20):
            if not self._port_open(5001):
                return
            time.sleep(0.25)
        raise RuntimeError("El puerto 5001 sigue ocupado despues de detener el servicio IA.")

    def _stop_ai(self, *, allow_project_process: bool) -> None:
        process = self.processes.get("IA")
        if process is not None and process.poll() is None:
            self._stop_process("IA")
        elif self._port_open(5001) and allow_project_process:
            self._stop_external_project_ai()
        elif self._port_open(5001):
            raise RuntimeError("La IA esta activa pero no fue iniciada por este panel.")

    def _stop_mysql_if_started(self) -> None:
        if not self.mysql_service_started:
            return
        service_name = self.mysql_service_started.replace("'", "''")
        script = (
            f"Stop-Service -Name '{service_name}' -ErrorAction Stop; "
            f"Write-Output 'DETENIDO:{service_name}'"
        )
        result = subprocess.run(
            ["powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", script],
            capture_output=True,
            text=True,
            timeout=20,
            check=False,
        )
        if result.returncode != 0:
            raise RuntimeError(result.stderr.strip() or "No se pudo detener el servicio MySQL.")
        self._log("Se detuvo el servicio MySQL iniciado por este panel.")
        self.mysql_service_started = None

    def _stop_all(self) -> None:
        errors: list[str] = []
        for stop in (
            lambda: self._stop_spring(allow_project_process=True),
            lambda: self._stop_ai(allow_project_process=True),
            self._stop_mysql_if_started,
        ):
            try:
                stop()
            except Exception as exc:
                errors.append(str(exc))
                self._log(f"[ERROR] {exc}")
        if errors:
            raise RuntimeError("Algunos servicios no pudieron detenerse: " + "; ".join(errors))
        self._log("Detenidos los servicios administrados por este panel.")

    def stop_all(self) -> None:
        self._run_action("Detener Todo", self._stop_all)

    def _restart_ai(self) -> None:
        self._load_ai_config()
        self._stop_ai(allow_project_process=True)
        self._start_ai()

    def restart_ai(self) -> None:
        self._run_action("Reiniciar Servicio IA", self._restart_ai)

    def retrain_model(self) -> None:
        self._run_action("Reentrenar Modelo", self._retrain_model)

    def _run_training_command(self, command: list[str]) -> None:
        process = subprocess.Popen(
            command,
            cwd=ROOT,
            env=self._service_environment(),
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding="utf-8",
            errors="replace",
            bufsize=1,
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
        if process.stdout is not None:
            for line in process.stdout:
                self._log(f"[ENTRENAMIENTO] {line.rstrip()}")
        return_code = process.wait()
        if return_code != 0:
            raise RuntimeError(f"El entrenamiento termino con codigo {return_code}.")

    def _verify_model_loads(self) -> None:
        probe = (
            "import warnings, sklearn; "
            "from sklearn.exceptions import InconsistentVersionWarning; "
            "warnings.simplefilter('error', InconsistentVersionWarning); "
            "from ia.motor_triaje import _cargar_modelo; "
            "assert _cargar_modelo() is not None, 'El clasificador no esta disponible'; "
            "print('Modelo cargado sin incompatibilidad de version; scikit-learn ' + sklearn.__version__)"
        )
        self._run_training_command([str(self.python_exe), "-u", "-c", probe])

    def _test_triage_endpoint(self, token: str) -> None:
        payload = json.dumps(
            {"mensaje": MODEL_TEST_MESSAGE, "historial": ""},
            ensure_ascii=False,
        ).encode("utf-8")
        request = urllib.request.Request(
            f"{AI_URL}/internal/ai/v1/triaje",
            data=payload,
            headers={
                "Content-Type": "application/json",
                "X-AI-Service-Token": token,
            },
            method="POST",
        )
        with urllib.request.urlopen(request, timeout=60) as response:
            result = json.loads(response.read().decode("utf-8"))
        specialty_id = result.get("id_especialidad")
        specialty = result.get("derivacion")
        if (
            response.status != 200
            or result.get("status") != "success"
            or not isinstance(specialty_id, int)
            or not 1 <= specialty_id <= 22
            or not isinstance(specialty, str)
            or not specialty.strip()
        ):
            raise RuntimeError(f"La prueba de triaje devolvio una respuesta inesperada: {result}")
        self._log(
            f"Prueba de triaje correcta: HTTP 200; especialidad {specialty} "
            f"(ID {specialty_id}); prioridad {result.get('prioridad')}."
        )

    def _retrain_model(self) -> None:
        token, _ = self._load_ai_config()
        self._log("Deteniendo la IA antes de reemplazar el artefacto del modelo...")
        self._stop_ai(allow_project_process=True)
        training_error: Exception | None = None
        try:
            self._run_training_command(
                [str(self.python_exe), "-u", "-m", "ia.entrenar_modelo"]
            )
            self._verify_model_loads()
        except Exception as exc:
            training_error = exc

        try:
            self._start_ai()
        except Exception as restart_error:
            if training_error is not None:
                raise RuntimeError(
                    f"El entrenamiento fallo ({training_error}) y tampoco se pudo reiniciar IA: "
                    f"{restart_error}"
                ) from restart_error
            raise

        if training_error is not None:
            raise RuntimeError(
                f"El modelo anterior se conserva si el entrenamiento no pudo completarse: {training_error}"
            ) from training_error
        self._test_triage_endpoint(token)

    def _on_close(self) -> None:
        has_managed_process = any(
            process is not None and process.poll() is None for process in self.processes.values()
        ) or self.mysql_service_started is not None
        if not has_managed_process:
            self.monitor_stop.set()
            self.window.destroy()
            return
        if self.action_busy:
            messagebox.showinfo("Operacion en curso", "Espera a que termine la operacion actual.")
            return
        if not messagebox.askyesno(
            "Cerrar panel",
            "Cerrar el panel tambien detendra los servicios iniciados o administrados por el.",
        ):
            return
        self.closing_after_stop = True
        self._run_action("Cerrar y detener servicios", self._stop_all)


def main() -> None:
    window = tk.Tk()
    HospitalControlPanel(window)
    window.mainloop()


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        try:
            messagebox.showerror("Panel de control", str(exc))
        except tk.TclError:
            print(f"No se pudo iniciar el panel: {exc}", file=sys.stderr)
