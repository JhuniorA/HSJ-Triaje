from functools import wraps
from flask import session, flash, redirect, url_for

def login_required(f):
    @wraps(f)
    def decorated_function(*args, **kwargs):
        if 'id_usuario' not in session:
            flash('Por favor, inicia sesión para acceder al sistema.', 'warning')
            return redirect(url_for('login'))
        return f(*args, **kwargs)
    return decorated_function

def role_required(role_name):
    def decorator(f):
        @wraps(f)
        def decorated_function(*args, **kwargs):
            if 'id_usuario' not in session:
                flash('Por favor, inicia sesión.', 'warning')
                return redirect(url_for('login'))
            if session.get('rol') != role_name:
                flash('No tienes permisos para acceder a esta sección.', 'danger')
                return redirect(url_for('login'))
            return f(*args, **kwargs)
        return decorated_function
    return decorator

def admin_required(f):
    @wraps(f)
    def decorated_function(*args, **kwargs):
        if 'id_usuario' not in session or session.get('rol') != 'ADMIN':
            flash('Acceso denegado. Se requieren permisos de Administrador.', 'danger')
            return redirect(url_for('login'))
        return f(*args, **kwargs)
    return decorated_function

def medico_required(f):
    @wraps(f)
    def decorated_function(*args, **kwargs):
        if 'id_usuario' not in session or session.get('rol') != 'MEDICO':
            flash('Acceso denegado. Se requieren permisos de Médico.', 'danger')
            return redirect(url_for('login'))
        return f(*args, **kwargs)
    return decorated_function

def paciente_required(f):
    @wraps(f)
    def decorated_function(*args, **kwargs):
        if 'id_usuario' not in session or session.get('rol') != 'PACIENTE':
            flash('Acceso denegado. Esta sección es solo para pacientes.', 'warning')
            return redirect(url_for('login'))
        return f(*args, **kwargs)
    return decorated_function