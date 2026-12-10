# -*- coding: utf-8 -*-
"""Convierte el Markdown limitado de SQLGPT en HTML seguro para la interfaz."""

import html
import re

_ENCABEZADO = re.compile(r"^(#{1,6})\s+(.+)$")
_ENCABEZADO_NEGRITA = re.compile(r"^\*\*(.+)\*\*$")
_NEGRITA = re.compile(r"\*\*(.+?)\*\*")
_CURSIVA = re.compile(r"(?<!\*)\*([^*\n]+)\*(?!\*)")
_ITEM_LISTA = re.compile(r"^[-*]\s+(.+)$")
_ITEM_ORDENADO = re.compile(r"^\d+[.)]\s+(.+)$")


def _en_linea(texto: str) -> str:
    seguro = html.escape(texto, quote=False)
    seguro = _NEGRITA.sub(
        r'<strong class="font-semibold text-slate-900">\1</strong>', seguro
    )
    seguro = _CURSIVA.sub(r"<em>\1</em>", seguro)
    seguro = re.sub(r"`{1,3}", "", seguro)
    seguro = re.sub(r"#{2,6}", "", seguro)
    return seguro.replace("**", "")


def formatear_insights(markdown: str) -> str:
    """Renderiza títulos, párrafos, listas y énfasis sin aceptar HTML de la IA."""
    if not markdown or not markdown.strip():
        markdown = "No se encontraron hallazgos concretos para esta consulta."

    salida = []
    parrafo = []
    lista_abierta = None

    def cerrar_parrafo():
        if parrafo:
            texto = " ".join(parrafo)
            salida.append(
                '<p class="rounded-xl border border-slate-100 bg-slate-50 '
                f'px-4 py-3 leading-relaxed">{_en_linea(texto)}</p>'
            )
            parrafo.clear()

    def cerrar_lista():
        nonlocal lista_abierta
        if lista_abierta:
            salida.append(f"</{lista_abierta}>")
            lista_abierta = None

    for linea in (markdown or "").replace("\r\n", "\n").replace("\r", "\n").split("\n"):
        texto = linea.strip()
        if not texto:
            cerrar_parrafo()
            cerrar_lista()
            continue

        encabezado = _ENCABEZADO.match(texto)
        if encabezado:
            cerrar_parrafo()
            cerrar_lista()
            nivel = min(len(encabezado.group(1)), 3)
            clase = "text-base" if nivel == 2 else "text-sm"
            salida.append(
                f'<h{nivel} class="font-bold text-slate-800 {clase}">'
                f"{_en_linea(encabezado.group(2))}</h{nivel}>"
            )
            continue

        encabezado_negrita = _ENCABEZADO_NEGRITA.match(texto)
        if encabezado_negrita:
            cerrar_parrafo()
            cerrar_lista()
            salida.append(
                '<h3 class="font-bold text-slate-800 text-sm">'
                f"{_en_linea(encabezado_negrita.group(1))}</h3>"
            )
            continue

        item = _ITEM_LISTA.match(texto)
        tipo_lista = "ul" if item else None
        if not item:
            item = _ITEM_ORDENADO.match(texto)
            tipo_lista = "ol" if item else None
        if item:
            cerrar_parrafo()
            if lista_abierta != tipo_lista:
                cerrar_lista()
                salida.append(
                    f'<{tipo_lista} class="space-y-2 rounded-xl border '
                    'border-slate-100 bg-slate-50 px-5 py-4">'
                )
                lista_abierta = tipo_lista
            salida.append(
                f'<li class="pl-1 leading-relaxed">{_en_linea(item.group(1))}</li>'
            )
            continue

        cerrar_lista()
        parrafo.append(texto)

    cerrar_parrafo()
    cerrar_lista()
    return "\n".join(salida)
