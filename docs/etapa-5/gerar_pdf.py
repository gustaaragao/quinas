#!/usr/bin/env python3
"""Gera o PDF da documentação da Etapa 5 do Compilador Quinas a partir do Markdown.

Uso:
    python3 gerar_pdf.py
    python3 gerar_pdf.py -i etapa5.md -o etapa5.pdf

Não requer bibliotecas Python externas: converte o Markdown para HTML estilizado
e renderiza o PDF utilizando Chrome/Chromium em modo headless (ou WeasyPrint,
caso esteja instalado).
"""

from __future__ import annotations

import argparse
import html
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile

CSS = """
@page {
    size: A4;
    margin: 18mm 17mm 19mm 17mm;
    @bottom-left {
        content: "Compilador Quinas - Etapa 5 (Análise Semântica)";
        font-family: "Liberation Sans", "DejaVu Sans", Arial, sans-serif;
        font-size: 8pt;
        color: #64748b;
    }
    @bottom-right {
        content: "Página " counter(page) " de " counter(pages);
        font-family: "Liberation Sans", "DejaVu Sans", Arial, sans-serif;
        font-size: 8pt;
        color: #64748b;
    }
}

* {
    box-sizing: border-box;
}

body {
    font-family: "Liberation Sans", "DejaVu Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Arial, sans-serif;
    font-size: 9.8pt;
    line-height: 1.52;
    color: #1e293b;
    margin: 0;
    padding: 0;
}

h1 {
    font-size: 16.5pt;
    line-height: 1.25;
    color: #0f172a;
    margin: 0 0 8pt 0;
    padding-bottom: 6pt;
    border-bottom: 2px solid #1e3a5f;
    break-after: avoid;
}

h2 {
    font-size: 12.2pt;
    line-height: 1.3;
    color: #1e3a5f;
    margin: 15pt 0 6pt 0;
    padding-bottom: 3pt;
    border-bottom: 1px solid #cbd5e1;
    break-after: avoid;
}

h3 {
    font-size: 10.4pt;
    line-height: 1.3;
    color: #334155;
    margin: 10pt 0 4pt 0;
    break-after: avoid;
}

p {
    margin: 0 0 6.5pt 0;
    text-align: justify;
    hyphens: auto;
}

hr {
    border: none;
    border-top: 1px solid #e2e8f0;
    margin: 10pt 0;
}

blockquote {
    margin: 0 0 10pt 0;
    padding: 7pt 10pt;
    background: #f8fafc;
    border-left: 3.5px solid #1e3a5f;
    border-radius: 0 4px 4px 0;
    color: #334155;
    font-size: 9.2pt;
    break-inside: avoid;
}

blockquote p {
    margin: 0;
    text-align: left;
}

ul, ol {
    margin: 0 0 7pt 0;
    padding-left: 16pt;
}

li {
    margin-bottom: 3pt;
    text-align: justify;
}

li > ul, li > ol {
    margin-top: 3pt;
    margin-bottom: 3pt;
}

code {
    font-family: "DejaVu Sans Mono", "Liberation Mono", "Consolas", monospace;
    font-size: 8.4pt;
    background: #f1f5f9;
    color: #0f172a;
    padding: 1pt 3.5pt;
    border-radius: 3px;
    border: 0.5px solid #e2e8f0;
    hyphens: none;
}

pre {
    background: #f8fafc;
    border: 1px solid #cbd5e1;
    border-left: 3px solid #1e3a5f;
    border-radius: 4px;
    padding: 7.5pt 9.5pt;
    margin: 6pt 0 8.5pt 0;
    overflow-x: hidden;
    white-space: pre-wrap;
    word-break: break-word;
    break-inside: avoid;
}

pre code {
    background: transparent;
    border: none;
    padding: 0;
    font-size: 7.6pt;
    line-height: 1.44;
    color: #0f172a;
}

table {
    width: 100%;
    border-collapse: collapse;
    margin: 7pt 0 9pt 0;
    font-size: 8.8pt;
    line-height: 1.4;
}

thead {
    display: table-header-group;
}

tr {
    break-inside: avoid;
}

th {
    background: #1e3a5f;
    color: #ffffff;
    font-weight: 600;
    text-align: left;
    padding: 5.5pt 7pt;
    border: 1px solid #1e3a5f;
}

td {
    padding: 5pt 7pt;
    border: 1px solid #cbd5e1;
    vertical-align: top;
}

tbody tr:nth-child(even) {
    background: #f8fafc;
}

strong {
    color: #0f172a;
}

a {
    color: #1d4ed8;
    text-decoration: none;
}
"""


def _format_inline(text: str) -> str:
    """Converte formatação inline de Markdown (código, negrito, itálico, links)."""
    code_tokens: list[str] = []

    def _stash_code(match: re.Match[str]) -> str:
        raw = match.group(1).replace(r"\|", "|")
        code_tokens.append(f"<code>{html.escape(raw)}</code>")
        return f"\x00CODE{len(code_tokens) - 1}\x00"

    text = re.sub(r"`([^`]+)`", _stash_code, text)
    text = html.escape(text)
    text = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", r'<a href="\2">\1</a>', text)
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    text = re.sub(r"(?<!\*)\*([^*]+)\*(?!\*)", r"<em>\1</em>", text)

    for idx, token in enumerate(code_tokens):
        text = text.replace(f"\x00CODE{idx}\x00", token)
    return text


def _split_table_row(line: str) -> list[str]:
    stripped = line.strip()
    if stripped.startswith("|"):
        stripped = stripped[1:]
    if stripped.endswith("|") and not stripped.endswith(r"\|"):
        stripped = stripped[:-1]
    cells = re.split(r"(?<!\\)\|", stripped)
    return [cell.strip().replace(r"\|", "|") for cell in cells]


def _is_table_separator(line: str) -> bool:
    stripped = line.strip()
    if "|" not in stripped:
        return False
    cells = _split_table_row(stripped)
    return bool(cells) and all(re.fullmatch(r":?-{3,}:?", c) for c in cells)


def _match_list_item(line: str) -> tuple[int, str, str] | None:
    match = re.match(r"^(\s*)([-*]|\d+\.)\s+(.*)$", line)
    if not match:
        return None
    indent = len(match.group(1).expandtabs(4))
    marker = match.group(2)
    tag = "ol" if marker.endswith(".") else "ul"
    return indent, tag, match.group(3)


def markdown_to_html(md_text: str) -> str:
    """Converte um documento Markdown em corpo HTML."""
    lines = md_text.replace("\r\n", "\n").split("\n")
    out: list[str] = []
    i = 0
    n = len(lines)

    while i < n:
        line = lines[i]
        stripped = line.strip()

        if not stripped:
            i += 1
            continue

        # Bloco de código cercado (```)
        fence = re.match(r"^```(\w*)\s*$", stripped)
        if fence:
            lang = fence.group(1)
            code_lines: list[str] = []
            i += 1
            while i < n and not re.match(r"^```\s*$", lines[i].strip()):
                code_lines.append(lines[i])
                i += 1
            i += 1  # pula fechamento ```
            cls = f' class="language-{html.escape(lang)}"' if lang else ""
            body = html.escape("\n".join(code_lines))
            out.append(f"<pre><code{cls}>{body}</code></pre>")
            continue

        # Linha horizontal
        if re.fullmatch(r"(-{3,}|\*{3,}|_{3,})", stripped):
            out.append("<hr>")
            i += 1
            continue

        # Títulos (# a ####)
        heading = re.match(r"^(#{1,4})\s+(.*)$", stripped)
        if heading:
            level = len(heading.group(1))
            out.append(f"<h{level}>{_format_inline(heading.group(2).strip())}</h{level}>")
            i += 1
            continue

        # Citação (> ...)
        if stripped.startswith(">"):
            quote_lines: list[str] = []
            while i < n and lines[i].strip().startswith(">"):
                content = re.sub(r"^>\s?", "", lines[i].strip())
                hard_break = lines[i].rstrip("\r\n").endswith("  ")
                quote_lines.append(_format_inline(content) + ("<br>" if hard_break else ""))
                i += 1
            out.append("<blockquote><p>" + "\n".join(quote_lines) + "</p></blockquote>")
            continue

        # Tabela Markdown
        if "|" in stripped and i + 1 < n and _is_table_separator(lines[i + 1]):
            headers = _split_table_row(lines[i])
            i += 2
            rows: list[list[str]] = []
            while i < n and lines[i].strip() and "|" in lines[i]:
                rows.append(_split_table_row(lines[i]))
                i += 1
            thead = "".join(f"<th>{_format_inline(h)}</th>" for h in headers)
            tbody_rows = []
            for row in rows:
                padded = row + [""] * max(0, len(headers) - len(row))
                tds = "".join(f"<td>{_format_inline(c)}</td>" for c in padded[: len(headers)])
                tbody_rows.append(f"<tr>{tds}</tr>")
            out.append(
                f"<table><thead><tr>{thead}</tr></thead>"
                f"<tbody>{''.join(tbody_rows)}</tbody></table>"
            )
            continue

        # Listas ordenadas e não ordenadas (com suporte a aninhamento)
        if _match_list_item(line) is not None:
            stack: list[tuple[int, str]] = []
            li_open: list[bool] = []

            while i < n:
                if not lines[i].strip():
                    # Permite linha em branco dentro de lista apenas se a próxima continuar a lista
                    if i + 1 < n and _match_list_item(lines[i + 1]) is not None:
                        i += 1
                        continue
                    break

                item = _match_list_item(lines[i])
                if item is None:
                    # Linha de continuação indentada do item anterior
                    if lines[i].startswith("  ") and out:
                        out[-1] = out[-1] + " " + _format_inline(lines[i].strip())
                        i += 1
                        continue
                    break

                indent, tag, content = item
                if not stack:
                    stack.append((indent, tag))
                    li_open.append(False)
                    out.append(f"<{tag}>")
                elif indent > stack[-1][0]:
                    stack.append((indent, tag))
                    li_open.append(False)
                    out.append(f"<{tag}>")
                else:
                    while len(stack) > 1 and indent < stack[-1][0]:
                        if li_open.pop():
                            out.append("</li>")
                        _, closed_tag = stack.pop()
                        out.append(f"</{closed_tag}>")
                    if li_open[-1]:
                        out.append("</li>")
                        li_open[-1] = False
                    if tag != stack[-1][1]:
                        _, closed_tag = stack.pop()
                        out.append(f"</{closed_tag}>")
                        stack.append((indent, tag))
                        out.append(f"<{tag}>")

                out.append(f"<li>{_format_inline(content)}")
                li_open[-1] = True
                i += 1

            while stack:
                if li_open.pop():
                    out.append("</li>")
                _, closed_tag = stack.pop()
                out.append(f"</{closed_tag}>")
            continue

        # Parágrafo comum
        para_lines: list[str] = []
        while i < n and lines[i].strip():
            cur = lines[i].strip()
            if (
                cur.startswith(("#", ">", "```"))
                or re.fullmatch(r"(-{3,}|\*{3,}|_{3,})", cur)
                or _match_list_item(lines[i]) is not None
                or ("|" in cur and i + 1 < n and _is_table_separator(lines[i + 1]))
            ):
                break
            para_lines.append(cur)
            i += 1
        out.append(f"<p>{_format_inline(' '.join(para_lines))}</p>")

    return "\n".join(out)


def build_html_document(md_text: str, title: str) -> str:
    body = markdown_to_html(md_text)
    return (
        "<!DOCTYPE html>\n"
        '<html lang="pt-BR">\n'
        "<head>\n"
        '  <meta charset="UTF-8">\n'
        f"  <title>{html.escape(title)}</title>\n"
        f"  <style>{CSS}</style>\n"
        "</head>\n"
        "<body>\n"
        f"{body}\n"
        "</body>\n"
        "</html>\n"
    )


def find_browser() -> str | None:
    for candidate in ("google-chrome", "chromium", "chromium-browser", "microsoft-edge"):
        path = shutil.which(candidate)
        if path:
            return path
    return None


def render_pdf_with_browser(browser: str, html_doc: str, output_pdf: pathlib.Path) -> None:
    with tempfile.TemporaryDirectory() as tmpdir:
        html_path = pathlib.Path(tmpdir) / "document.html"
        html_path.write_text(html_doc, encoding="utf-8")

        cmd = [
            browser,
            "--headless",
            "--disable-gpu",
            "--no-pdf-header-footer",
            f"--print-to-pdf={output_pdf.resolve()}",
            html_path.resolve().as_uri(),
        ]
        result = subprocess.run(cmd, capture_output=True, text=True, check=False)
        if result.returncode != 0 or not output_pdf.exists():
            raise RuntimeError(
                f"Falha ao gerar PDF com {browser} (código {result.returncode}): {result.stderr}"
            )


def render_pdf_with_weasyprint(html_doc: str, output_pdf: pathlib.Path) -> None:
    import weasyprint  # type: ignore[import-not-found]

    weasyprint.HTML(string=html_doc).write_pdf(str(output_pdf))


def main() -> int:
    script_dir = pathlib.Path(__file__).resolve().parent
    parser = argparse.ArgumentParser(
        description="Converte a documentação Markdown da Etapa 5 em PDF."
    )
    parser.add_argument(
        "-i",
        "--input",
        type=pathlib.Path,
        default=script_dir / "etapa5.md",
        help="Arquivo Markdown de entrada (padrão: etapa5.md).",
    )
    parser.add_argument(
        "-o",
        "--output",
        type=pathlib.Path,
        default=script_dir / "etapa5.pdf",
        help="Arquivo PDF de saída (padrão: etapa5.pdf).",
    )
    args = parser.parse_args()

    input_md: pathlib.Path = args.input.resolve()
    output_pdf: pathlib.Path = args.output.resolve()

    if not input_md.exists():
        print(f"Erro: arquivo Markdown não encontrado: {input_md}", file=sys.stderr)
        return 1

    md_text = input_md.read_text(encoding="utf-8")
    title = "Compilador Quinas - Etapa 5"
    html_doc = build_html_document(md_text, title=title)
    output_pdf.parent.mkdir(parents=True, exist_ok=True)

    browser = find_browser()
    if browser:
        render_pdf_with_browser(browser, html_doc, output_pdf)
    else:
        try:
            render_pdf_with_weasyprint(html_doc, output_pdf)
        except ImportError:
            print(
                "Erro: nenhum navegador Chromium/Chrome encontrado no PATH e WeasyPrint não está instalado.",
                file=sys.stderr,
            )
            return 1

    print(f"PDF gerado com sucesso: {output_pdf}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
