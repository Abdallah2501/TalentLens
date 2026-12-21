"""Validation du chatbot sur la composition isolée scripts/compose.chat-check.yml."""
import io
import json
import time
import urllib.error
import urllib.request
import uuid

API = "http://127.0.0.1:18080"
AI = "http://127.0.0.1:18001"
INTERNAL = "chat-check-internal"


def call(base, path, method="GET", token=None, body=None, content_type="application/json", expected=200, internal=False):
    headers = {}
    if token:
        headers["Authorization"] = "Bearer " + token
    if internal:
        headers["X-Internal-Token"] = INTERNAL
    if body is not None:
        headers["Content-Type"] = content_type
        if not isinstance(body, bytes):
            body = json.dumps(body).encode()
    req = urllib.request.Request(base + path, data=body, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=200) as res:
            status, data = res.status, res.read()
    except urllib.error.HTTPError as e:
        status, data = e.code, e.read()
    if status not in (expected if isinstance(expected, tuple) else (expected,)):
        raise AssertionError(f"{method} {path}: {status} {data[:300]!r}")
    return json.loads(data) if data else None


def pdf(text):
    stream = f"BT /F1 12 Tf 50 750 Td ({text}) Tj ET".encode()
    objects = [b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
        b"<< /Length " + str(len(stream)).encode() + b" >>\nstream\n" + stream + b"\nendstream"]
    out = io.BytesIO(); out.write(b"%PDF-1.4\n"); offsets = [0]
    for i, obj in enumerate(objects, 1):
        offsets.append(out.tell()); out.write(f"{i} 0 obj\n".encode() + obj + b"\nendobj\n")
    start = out.tell(); out.write(f"xref\n0 {len(offsets)}\n0000000000 65535 f \n".encode())
    for offset in offsets[1:]:
        out.write(f"{offset:010d} 00000 n \n".encode())
    out.write(f"trailer\n<< /Size {len(offsets)} /Root 1 0 R >>\nstartxref\n{start}\n%%EOF\n".encode())
    return out.getvalue()


def multipart(name, data, visible=True):
    boundary = "chatcheck" + uuid.uuid4().hex
    body = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"publicAccess\"\r\n\r\n{str(visible).lower()}\r\n"
            f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{name}\"\r\n"
            "Content-Type: application/octet-stream\r\n\r\n").encode() + data + f"\r\n--{boundary}--\r\n".encode()
    return body, "multipart/form-data; boundary=" + boundary


def main():
    admin = call(API, "/api/auth/login", "POST", body={"email":"admin@recrutement.ma","password":"ChatCheckAdmin123"})["token"]
    def create_company(name):
        return call(API, "/api/admin/entreprises", "POST", admin, {"name":name})["id"]
    cgi, ocp = create_company("CGI Maroc"), create_company("OCP")
    docs = []
    for cid, name, content in [
        (cgi, "cgi.pdf", pdf("CGI Maroc develops software engineering and cloud services.")),
        (ocp, "ocp.pdf", pdf("OCP produces phosphate and operates mining facilities."))]:
        body, typ = multipart(name, content)
        doc = call(API, f"/api/admin/entreprises/{cid}/documents", "POST", admin, body, typ)
        docs.append(doc["id"])
    for _ in range(120):
        current = [call(API, f"/api/admin/entreprises/{cid}/documents", token=admin)[0] for cid in (cgi, ocp)]
        if all(d["status"] == "INDEXE" for d in current):
            break
        if any(d["status"] == "ERREUR" for d in current):
            raise AssertionError("Indexation en erreur")
        time.sleep(3)
    else:
        raise AssertionError("Indexation trop longue")
    for cid, doc, q in [(cgi, docs[0], "Quels sont les services cloud et logiciels de CGI ?"),
                        (ocp, docs[1], "What phosphate mining operations does OCP have?")]:
        chunks = call(AI, "/documents/search", "POST", body={"company_id":cid,"query":q,"public_only":True}, internal=True)["chunks"]
        assert chunks and all(c["documentId"] == doc and c["page"] == 1 for c in chunks)
    call(AI, "/documents/search", "POST", body={"company_id":cgi,"query":"cloud"}, expected=403)
    users = []
    for n in (1, 2):
        email = f"candidate{n}@example.com"
        users.append(call(API, "/api/auth/register", "POST", body={"fullName":f"Candidate {n}","email":email,"password":"Candidate123"}, expected=201)["token"])
    conv = call(API, "/api/chat/conversations", "POST", users[0], {"companyId":cgi})["id"]
    call(API, f"/api/chat/conversations/{conv}/messages", token=users[1], expected=404)
    call(API, f"/api/chat/conversations/{conv}", "DELETE", users[1], expected=404)
    call(API, f"/api/chat/conversations/{conv}/messages", "POST", users[0],
         {"question":"Comment préparer un entretien ?", "mode":"GENERAL"}, expected=502)
    empty = create_company("Entreprise sans documents")
    no = call(API, "/api/chat/conversations", "POST", users[0], {"companyId":empty})["id"]
    reply = call(API, f"/api/chat/conversations/{no}/messages", "POST", users[0],
                 {"question":"Quels sont ses métiers ?", "mode":"DOCUMENTS"})
    assert not reply["sources"] and "suffisamment" in reply["content"]
    assert len(call(API, f"/api/chat/conversations/{no}/messages", token=users[0])) == 2
    call(API, f"/api/chat/conversations/{no}", "PATCH", users[0], {"title":"Historique test"})
    call(API, f"/api/chat/conversations/{no}", "DELETE", users[0])
    call(API, "/api/admin/entreprises", "POST", users[0], {"name":"Interdit"}, expected=403)
    recruiter = call(API, "/api/admin/users", "POST", admin,
        {"fullName":"Recruiter CGI","email":"recruiter@example.com","password":"Recruiter123","role":"RECRUITER"}, expected=201)
    call(API, f"/api/admin/entreprises/{cgi}/recruteurs/{recruiter['id']}", "PUT", admin)
    rec = call(API, "/api/auth/login", "POST", body={"email":"recruiter@example.com","password":"Recruiter123"})["token"]
    call(API, "/api/admin/entreprises", "POST", rec, {"name":"Interdit"}, expected=403)
    call(API, "/api/chat/conversations", "POST", rec, {"companyId":ocp}, expected=403)
    job = call(API, "/api/recruiter/jobs", "POST", rec,
        {"title":"Développeur Java","description":"Développement backend Java","requiredSkills":["Java"],"minExperienceYears":1}, expected=201)
    call(API, f"/api/recruiter/jobs/{job['id']}/publish", "POST", rec)
    offers = call(API, f"/api/entreprises/{cgi}/offres", token=users[0])
    assert any(o["id"] == job["id"] for o in offers)
    pinned = call(API, "/api/chat/conversations", "POST", users[0], {"offerId":job["id"]})["id"]
    call(API, f"/api/chat/conversations/{pinned}/messages", "POST", users[0],
         {"question":"Quelles compétences pour cette offre ?","mode":"OFFRES"}, expected=502)
    body, typ = multipart("replacement.txt", b"CGI provides software engineering services.")
    call(API, f"/api/admin/documents/{docs[0]}", "PUT", admin, body, typ)
    call(API, f"/api/admin/documents/{docs[0]}", "DELETE", admin)
    call(API, f"/api/admin/documents/{docs[1]}", "DELETE", admin)
    print("Validation des parcours accessibles sans clé Gemini réussie.")


if __name__ == "__main__":
    main()

