"""
Generates the StudyTracker design diagrams in two formats from one description:
  * <name>.drawio  - editable source for diagrams.net (app.diagrams.net -> File -> Open)
  * <name>.svg     - image used in the README and report (converted to PNG for the report)

Run:  python3 diagrams.py
Edit the diagrams either here or directly in diagrams.net.
"""
from html import escape
from pathlib import Path

OUT = Path(__file__).parent

COLORS = {
    "client": ("#e8eefc", "#2f5bea"),
    "server": ("#ffffff", "#1d2433"),
    "core": ("#fff6e0", "#b26b00"),
    "data": ("#e3f4ea", "#1f8a4c"),
    "actor": ("#f2f2f2", "#555555"),
    "note": ("#fffbe6", "#b9a14a"),
    "table": ("#ffffff", "#1d2433"),
}


class Diagram:
    def __init__(self, name, width, height, title):
        self.name, self.width, self.height, self.title = name, width, height, title
        self.shapes, self.edges, self.zones, self.lines = [], [], [], []

    def zone(self, x, y, w, h, label):
        self.zones.append((x, y, w, h, label))

    def box(self, sid, x, y, w, h, text, kind="server", bold_first=True, align="center"):
        self.shapes.append(dict(id=sid, x=x, y=y, w=w, h=h, text=text, kind=kind,
                                bold_first=bold_first, align=align))

    def edge(self, src, dst, label="", points=(), dashed=False, start=None, end=None, label_pos=None):
        """start/end: (x, y) absolute anchor points on the source/target borders."""
        self.edges.append(dict(src=src, dst=dst, label=label, points=list(points), dashed=dashed,
                               start=start, end=end, label_pos=label_pos))

    def vline(self, x, y1, y2):
        self.lines.append((x, y1, y2))

    def _shape(self, sid):
        return next(s for s in self.shapes if s["id"] == sid)

    def _anchor(self, s, pt):
        if pt is None:
            return (s["x"] + s["w"] / 2, s["y"] + s["h"] / 2)
        return pt

    # ---------------- SVG ----------------
    def svg(self):
        o = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{self.width}" height="{self.height}" '
             f'viewBox="0 0 {self.width} {self.height}" font-family="Helvetica, Arial, sans-serif">',
             '<defs><marker id="arr" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="8" markerHeight="8" '
             'orient="auto-start-reverse"><path d="M0,0 L10,5 L0,10 z" fill="#333"/></marker></defs>',
             f'<rect width="100%" height="100%" fill="#ffffff"/>',
             f'<text x="20" y="30" font-size="18" font-weight="bold" fill="#1d2433">{escape(self.title)}</text>']
        for x, y, w, h, label in self.zones:
            o.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="12" fill="#fafbfc" '
                     f'stroke="#98a2b3" stroke-width="1.5" stroke-dasharray="7 5"/>')
            o.append(f'<text x="{x + 12}" y="{y + 20}" font-size="13" font-weight="bold" fill="#475467">{escape(label)}</text>')
        for x, y1, y2 in self.lines:
            o.append(f'<line x1="{x}" y1="{y1}" x2="{x}" y2="{y2}" stroke="#98a2b3" stroke-width="1.5" stroke-dasharray="6 5"/>')
        for s in self.shapes:
            fill, stroke = COLORS[s["kind"]]
            rx = 30 if s["kind"] == "actor" else 8
            o.append(f'<rect x="{s["x"]}" y="{s["y"]}" width="{s["w"]}" height="{s["h"]}" rx="{rx}" '
                     f'fill="{fill}" stroke="{stroke}" stroke-width="1.6"/>')
            lines = s["text"].split("\n")
            lh = 16
            if s["align"] == "left":
                # Table style: header line, separator, then fields.
                o.append(f'<rect x="{s["x"]}" y="{s["y"]}" width="{s["w"]}" height="28" rx="8" fill="{stroke}"/>')
                o.append(f'<rect x="{s["x"]}" y="{s["y"] + 20}" width="{s["w"]}" height="8" fill="{stroke}"/>')
                o.append(f'<text x="{s["x"] + s["w"] / 2}" y="{s["y"] + 19}" font-size="14" font-weight="bold" '
                         f'fill="#ffffff" text-anchor="middle">{escape(lines[0])}</text>')
                for i, line in enumerate(lines[1:]):
                    o.append(f'<text x="{s["x"] + 10}" y="{s["y"] + 46 + i * 18}" font-size="12.5" '
                             f'fill="#1d2433">{escape(line)}</text>')
            else:
                y0 = s["y"] + s["h"] / 2 - (len(lines) - 1) * lh / 2 + 5
                for i, line in enumerate(lines):
                    weight = "bold" if (i == 0 and s["bold_first"]) else "normal"
                    size = 14 if i == 0 else 12
                    o.append(f'<text x="{s["x"] + s["w"] / 2}" y="{y0 + i * lh}" font-size="{size}" '
                             f'font-weight="{weight}" fill="#1d2433" text-anchor="middle">{escape(line)}</text>')
        for e in self.edges:
            a = self._anchor(self._shape(e["src"]), e["start"]) if e["src"] else e["start"]
            b = self._anchor(self._shape(e["dst"]), e["end"]) if e["dst"] else e["end"]
            pts = [a, *e["points"], b]
            d = " ".join(f"{'M' if i == 0 else 'L'}{x},{y}" for i, (x, y) in enumerate(pts))
            dash = ' stroke-dasharray="6 4"' if e["dashed"] else ""
            o.append(f'<path d="{d}" fill="none" stroke="#333" stroke-width="1.5"{dash} marker-end="url(#arr)"/>')
            if e["label"]:
                if e["label_pos"]:
                    lx, ly = e["label_pos"]
                else:
                    mid = len(pts) // 2
                    (x1, y1), (x2, y2) = pts[mid - 1], pts[mid]
                    lx, ly = (x1 + x2) / 2, (y1 + y2) / 2 - 6
                for i, line in enumerate(e["label"].split("\n")):
                    o.append(f'<text x="{lx}" y="{ly + i * 14}" font-size="11.5" fill="#344054" '
                             f'text-anchor="middle" stroke="#ffffff" stroke-width="4" paint-order="stroke">'
                             f'{escape(line)}</text>')
        o.append("</svg>")
        return "\n".join(o)

    # ---------------- draw.io ----------------
    def drawio(self):
        cells = ['<mxCell id="0"/>', '<mxCell id="1" parent="0"/>']
        n = 0
        for x, y, w, h, label in self.zones:
            n += 1
            cells.append(f'<mxCell id="zone{n}" value="{escape(label)}" style="rounded=1;arcSize=4;dashed=1;'
                         f'fillColor=#fafbfc;strokeColor=#98a2b3;verticalAlign=top;align=left;spacingLeft=10;'
                         f'fontStyle=1;fontColor=#475467;" vertex="1" parent="1">'
                         f'<mxGeometry x="{x}" y="{y}" width="{w}" height="{h}" as="geometry"/></mxCell>')
        cells.append(f'<mxCell id="title" value="{escape(self.title)}" style="text;fontSize=18;fontStyle=1;'
                     f'align=left;" vertex="1" parent="1"><mxGeometry x="20" y="10" width="800" height="30" '
                     f'as="geometry"/></mxCell>')
        for i, (x, y1, y2) in enumerate(self.lines):
            cells.append(f'<mxCell id="life{i}" style="endArrow=none;dashed=1;strokeColor=#98a2b3;" edge="1" parent="1">'
                         f'<mxGeometry relative="1" as="geometry"><mxPoint x="{x}" y="{y1}" as="sourcePoint"/>'
                         f'<mxPoint x="{x}" y="{y2}" as="targetPoint"/></mxGeometry></mxCell>')
        for s in self.shapes:
            fill, stroke = COLORS[s["kind"]]
            lines = s["text"].split("\n")
            if s["align"] == "left":
                html = f"<b>{escape(lines[0])}</b><hr>" + "<br>".join(escape(x) for x in lines[1:])
                style = (f"rounded=1;arcSize=6;whiteSpace=wrap;html=1;align=left;verticalAlign=top;spacingLeft=8;"
                         f"fillColor={fill};strokeColor={stroke};")
            else:
                first = f"<b>{escape(lines[0])}</b>" if s["bold_first"] else escape(lines[0])
                html = "<br>".join([first] + [escape(x) for x in lines[1:]])
                arc = "arcSize=50;" if s["kind"] == "actor" else ""
                style = f"rounded=1;{arc}whiteSpace=wrap;html=1;fillColor={fill};strokeColor={stroke};"
            cells.append(f'<mxCell id="{s["id"]}" value="{escape(html)}" style="{style}" vertex="1" parent="1">'
                         f'<mxGeometry x="{s["x"]}" y="{s["y"]}" width="{s["w"]}" height="{s["h"]}" as="geometry"/>'
                         f'</mxCell>')
        for i, e in enumerate(self.edges):
            style = "endArrow=block;endFill=1;html=1;rounded=0;fontSize=11;labelBackgroundColor=#ffffff;"
            if e["dashed"]:
                style += "dashed=1;"
            attrs = ""
            if e["src"]:
                s = self._shape(e["src"])
                a = self._anchor(s, e["start"])
                style += f"exitX={(a[0] - s['x']) / s['w']:.3f};exitY={(a[1] - s['y']) / s['h']:.3f};exitDx=0;exitDy=0;"
                attrs += f' source="{e["src"]}"'
            if e["dst"]:
                t = self._shape(e["dst"])
                b = self._anchor(t, e["end"])
                style += f"entryX={(b[0] - t['x']) / t['w']:.3f};entryY={(b[1] - t['y']) / t['h']:.3f};entryDx=0;entryDy=0;"
                attrs += f' target="{e["dst"]}"'
            pts = "".join(f'<mxPoint x="{x}" y="{y}"/>' for x, y in e["points"])
            geo = '<mxGeometry relative="1" as="geometry">'
            if not e["src"]:
                geo += f'<mxPoint x="{e["start"][0]}" y="{e["start"][1]}" as="sourcePoint"/>'
            if not e["dst"]:
                geo += f'<mxPoint x="{e["end"][0]}" y="{e["end"][1]}" as="targetPoint"/>'
            if pts:
                geo += f'<Array as="points">{pts}</Array>'
            geo += "</mxGeometry>"
            cells.append(f'<mxCell id="e{i}" value="{escape(e["label"]).replace(chr(10), "&lt;br&gt;")}" '
                         f'style="{style}" edge="1" parent="1"{attrs}>{geo}</mxCell>')
        body = "".join(cells)
        return (f'<mxfile host="app.diagrams.net"><diagram name="{escape(self.name)}">'
                f'<mxGraphModel dx="1200" dy="800" grid="1" gridSize="10" page="1" pageWidth="{self.width}" '
                f'pageHeight="{self.height}"><root>{body}</root></mxGraphModel></diagram></mxfile>')

    def save(self):
        (OUT / f"{self.name}.svg").write_text(self.svg(), encoding="utf-8")
        (OUT / f"{self.name}.drawio").write_text(self.drawio(), encoding="utf-8")


# ======================= Figure 3.1: system architecture =======================
def architecture():
    d = Diagram("architecture", 1120, 640, "Figure 3.1 - StudyTracker system architecture")
    d.zone(20, 60, 270, 560, "Student's device (browser) - untrusted")
    d.zone(420, 60, 470, 560, "Server - Spring Boot (Java 21) - trusted")
    d.zone(920, 60, 180, 560, "Storage")

    d.box("student", 55, 110, 200, 56, "Student\n(user)", "actor")
    d.box("spa", 40, 250, 230, 150, "React web app (SPA)\nLogin / Register page\nDashboard page\nSubject page\nkeeps the login token (JWT)", "client")

    d.box("filter", 445, 100, 420, 56, "Security layer\nJwtAuthFilter + Spring Security (checks token)")
    d.box("ctrl", 445, 195, 420, 56, "REST controllers\nAuthController, SubjectController (validation)")
    d.box("svc", 445, 300, 180, 80, "Services\nAuthService\nSubjectService")
    d.box("goal", 685, 300, 180, 80, "GoalCalculator\ndaily-goal rules (FR-04)", "core")
    d.box("pdf", 445, 420, 180, 64, "PdfPageCounter\nApache PDFBox", "core")
    d.box("files", 685, 420, 180, 64, "FileStorageService\nsaves / deletes PDFs")
    d.box("repo", 445, 530, 420, 56, "Repositories (Spring Data JPA)\nUserRepository, SubjectRepository, ...")

    d.box("upl", 937, 412, 146, 80, "Upload folder\nPDF files on disk", "data")
    d.box("db", 937, 522, 146, 74, "MySQL 8\nusers, subjects,\ndocuments, study_logs", "data")

    d.edge("student", "spa", "clicks, form input,\nPDF file", start=(155, 166), end=(155, 250), label_pos=(205, 202))
    d.edge("spa", "filter", "(1) HTTP request\nJSON or multipart\n+ Bearer JWT",
           start=(270, 280), end=(445, 128), points=[(330, 280), (330, 128)], label_pos=(378, 168))
    d.edge("ctrl", "spa", "(2) JSON response\ngoal, lists or\nerror message", start=(445, 235), end=(270, 370),
           points=[(380, 235), (380, 370)], dashed=True, label_pos=(330, 315))
    d.edge("filter", "ctrl", "authenticated request (user id)", start=(655, 156), end=(655, 195), label_pos=(760, 180))
    d.edge("ctrl", "svc", "validated request objects", start=(535, 251), end=(535, 300), label_pos=(535, 280))
    d.edge("svc", "goal", "pages,\ndates", start=(625, 340), end=(685, 340), label_pos=(655, 322))
    d.edge("svc", "pdf", "PDF bytes -> page count", start=(535, 380), end=(535, 420), label_pos=(535, 405))
    d.edge("svc", "files", "PDF bytes", start=(610, 380), end=(705, 420), label_pos=(670, 395))
    d.edge("files", "upl", "write /\ndelete file", start=(865, 452), end=(937, 452), label_pos=(901, 432))
    d.edge("svc", "repo", "entities", start=(460, 380), end=(460, 530), label_pos=(437, 515))
    d.edge("repo", "db", "SQL over\nJDBC", start=(865, 559), end=(937, 559), label_pos=(901, 539))
    d.save()


# ======================= Figure 3.2: data model =======================
def er_model():
    d = Diagram("er-diagram", 1000, 520, "Figure 3.2 - StudyTracker data model (MySQL tables)")
    d.box("users", 30, 160, 230, 136,
          "users\nid  BIGINT  PK\nname  VARCHAR(100)\nemail  VARCHAR(150)  UNIQUE\npassword_hash  (BCrypt)\ncreated_at  TIMESTAMP",
          "table", align="left")
    d.box("subjects", 360, 160, 230, 136,
          "subjects\nid  BIGINT  PK\nuser_id  FK -> users.id\nname  VARCHAR(120)\nexam_date  DATE\ncreated_at  TIMESTAMP",
          "table", align="left")
    d.box("documents", 700, 60, 270, 172,
          "documents\nid  BIGINT  PK\nsubject_id  FK -> subjects.id\noriginal_file_name\nstored_file_name  UNIQUE\npage_count  INT\nsize_bytes  BIGINT\nuploaded_at  TIMESTAMP",
          "table", align="left")
    d.box("logs", 700, 300, 270, 118,
          "study_logs\nid  BIGINT  PK\nsubject_id  FK -> subjects.id\nstudy_date  DATE\npages_studied  INT",
          "table", align="left")
    d.edge("users", "subjects", "1 owns N", start=(260, 228), end=(360, 228))
    d.edge("subjects", "documents", "1 has N", start=(590, 200), end=(700, 146), points=[(645, 200), (645, 146)],
           label_pos=(645, 176))
    d.edge("subjects", "logs", "1 has N", start=(590, 260), end=(700, 359), points=[(645, 260), (645, 359)],
           label_pos=(645, 315))
    d.box("n1", 30, 440, 940, 56,
          "Rules\nDeleting a subject deletes its documents and study logs. Daily goals are not stored; they are calculated from these tables each time.",
          "note")
    d.save()


# ======================= Figure 3.3: sequence for one upload =======================
def sequence():
    names = [("s_student", "Student"), ("s_spa", "React app"), ("s_filter", "JwtAuthFilter"),
             ("s_ctrl", "SubjectController"), ("s_svc", "SubjectService"), ("s_pdf", "PdfPageCounter"),
             ("s_files", "FileStorageService"), ("s_db", "MySQL")]
    d = Diagram("sequence-upload", 1240, 760, "Figure 3.3 - Sequence: uploading a PDF to a subject (FR-03, FR-04)")
    xs = {}
    for i, (sid, label) in enumerate(names):
        x = 30 + i * 150
        kind = "actor" if sid == "s_student" else ("data" if sid == "s_db" else "server")
        d.box(sid, x - 5, 60, 140, 44, label, kind)
        xs[sid] = x + 65
        d.vline(x + 65, 104, 660)

    msgs = [
        ("s_student", "s_spa", "1. choose PDF, click Upload", False),
        ("s_spa", "s_filter", "2. POST /api/subjects/7/documents\n(multipart file + Bearer JWT)", False),
        ("s_filter", "s_ctrl", "3. request + user id", False),
        ("s_ctrl", "s_svc", "4. uploadDocument(userId, 7, file)", False),
        ("s_svc", "s_db", "5. find subject 7 owned by this user", False),
        ("s_svc", "s_pdf", "6. countPages(bytes)", False),
        ("s_pdf", "s_svc", "7. 42 pages", True),
        ("s_svc", "s_files", "8. store(bytes)", False),
        ("s_files", "s_svc", "9. stored file name", True),
        ("s_svc", "s_db", "10. INSERT document (page_count = 42)", False),
        ("s_ctrl", "s_spa", "11. 201 Created {pageCount: 42}", True),
        ("s_spa", "s_student", "12. page shows new total\nand recalculated daily goal", True),
    ]
    y = 150
    for src, dst, label, dashed in msgs:
        d.edge(None, None, label, start=(xs[src], y), end=(xs[dst], y), dashed=dashed,
               label_pos=((xs[src] + xs[dst]) / 2, y - 8 - (14 if "\n" in label else 0)))
        y += 44
    d.box("err", 640, 680, 570, 64,
          "Error path (not a PDF, empty, or password-protected)\nSubjectService throws ApiException -> 400 with a clear message; nothing is stored",
          "note")
    d.save()


if __name__ == "__main__":
    architecture()
    er_model()
    sequence()
    print("Diagrams written to", OUT)
