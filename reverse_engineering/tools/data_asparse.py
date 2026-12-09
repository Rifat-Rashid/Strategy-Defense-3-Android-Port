"""Tiny structural parser for the deobfuscated ActionScript 2 of Strategy Defense 3.

The decompiler output is regular: one statement per line, braces on their own
lines.  This module turns a function body into a nested list/dict AST that
extract_ai.py and data_extract.py walk.  No gameplay knowledge lives here.
"""
import os
import re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
AS_PATH = os.path.join(ROOT, "reverse_engineering", "actionscript_deobf",
                       "scripts", "frame_97", "DoAction_2.as")
DATA_DIR = os.path.join(ROOT, "app", "src", "main", "assets", "data")


def read_source(path=AS_PATH):
    with open(path, "r", encoding="utf-8") as f:
        return f.read()


def function_span(lines, name):
    """Return (start, end) line indexes (0-based, end exclusive) of a top-level function."""
    start = None
    for i, ln in enumerate(lines):
        if ln.startswith("function " + name + "("):
            start = i
            break
    if start is None:
        raise KeyError(name)
    end = len(lines)
    for j in range(start + 1, len(lines)):
        if lines[j].startswith("function "):
            end = j
            break
    return start, end


def function_text(src, name):
    lines = src.split("\n")
    s, e = function_span(lines, name)
    return "\n".join(lines[s:e])


def function_lineno(src, name):
    lines = src.split("\n")
    return function_span(lines, name)[0] + 1


class Parser:
    def __init__(self, text):
        self.lines = [l.strip() for l in text.split("\n") if l.strip() != ""]
        self.pos = 0

    def parse_function(self):
        hdr = self.lines[self.pos]
        assert hdr.startswith("function "), hdr
        self.pos += 1
        return self.block()

    def block(self):
        assert self.lines[self.pos] == "{", (self.pos, self.lines[self.pos])
        self.pos += 1
        stmts = []
        while True:
            ln = self.lines[self.pos]
            if ln in ("}", "};"):
                self.pos += 1
                return stmts
            if ln.startswith("if(") or ln.startswith("while("):
                kind = "if" if ln.startswith("if(") else "while"
                cond = ln[ln.index("(") + 1:-1]
                self.pos += 1
                if kind == "while":
                    stmts.append({"type": "while", "cond": cond, "body": self.block()})
                    continue
                branches = [(cond, self.block())]
                while self.pos < len(self.lines):
                    nxt = self.lines[self.pos]
                    if nxt.startswith("else if("):
                        c = nxt[nxt.index("(") + 1:-1]
                        self.pos += 1
                        branches.append((c, self.block()))
                    elif nxt == "else":
                        self.pos += 1
                        branches.append((None, self.block()))
                        break
                    else:
                        break
                stmts.append({"type": "if", "branches": branches})
                continue
            self.pos += 1
            if self.pos < len(self.lines) and self.lines[self.pos] == "{" and ln.endswith("function()"):
                stmts.append({"type": "func", "text": ln, "body": self.block()})
                continue
            if self.pos < len(self.lines) and self.lines[self.pos] == "{" and ln.startswith("function"):
                stmts.append({"type": "func", "text": ln, "body": self.block()})
                continue
            stmts.append({"type": "stmt", "text": ln})


def parse_function(src, name):
    return Parser(function_text(src, name)).parse_function()


def walk(stmts):
    """Yield every statement node recursively (pre-order)."""
    for s in stmts:
        yield s
        if s["type"] == "if":
            for _, b in s["branches"]:
                yield from walk(b)
        elif s["type"] in ("while", "func"):
            yield from walk(s["body"])


def stmt_texts(stmts):
    return [s["text"] for s in stmts if s["type"] == "stmt"]


def num(s):
    f = float(s)
    return int(f) if f == int(f) else f
