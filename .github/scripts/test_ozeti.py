"""JUnit XML test raporlarından GitHub Actions özet sayfası için Markdown tablo üretir.

Kullanım: python3 test_ozeti.py "<başlık>" "<rapor deseni>" [--hepsi]

Surefire, Failsafe ve Vitest'in JUnit XML biçimini okur. Önce toplam sonuç (geçen, kırılan, atlanan, süre),
ardından kırılan testlerin adı ve nedeni yazılır; böylece hangi testin neden kırıldığı rapor indirilmeden görülür.
Varsayılan olarak test sınıfı başına bir satır özet katlanmış bölümde verilir; --hepsi ile her test ayrı satırdır
(E2E senaryoları gibi az sayıda ve her biri anlamlı testler için).
"""
import glob
import re
import sys
import xml.etree.ElementTree as ET
from collections import OrderedDict

MAX_REASON = 300
JAVA_CLASS = re.compile(r"[A-Za-z_$][\w$]*(\.[A-Za-z_$][\w$]*)+")


def short_group(name):
    """Java sınıfında paket adı atılır (com.yesilim.service.X → X); Vitest'teki dosya yolu olduğu gibi kalır."""
    if JAVA_CLASS.fullmatch(name) and not name.endswith((".ts", ".tsx", ".js", ".jsx")):
        return name.rsplit(".", 1)[-1]
    return name


def cell(text):
    """Markdown tablo hücresi: tek satır, '|' kaçışlı, uzunsa kısaltılmış."""
    text = " ".join((text or "").split()).replace("|", "\\|")
    return text if len(text) <= MAX_REASON else text[:MAX_REASON] + "…"


def cases(pattern):
    for path in sorted(glob.glob(pattern)):
        root = ET.parse(path).getroot()
        suites = [root] if root.tag == "testsuite" else root.iter("testsuite")
        for suite in suites:
            for case in suite.iter("testcase"):
                problem = case.find("failure")
                if problem is None:
                    problem = case.find("error")
                group = suite.get("name") or case.get("classname") or path
                reason = ""
                if problem is not None:
                    reason = problem.get("message") or (problem.text or "").strip().splitlines()[0:1]
                    reason = reason if isinstance(reason, str) else " ".join(reason)
                yield {
                    "group": short_group(group),
                    "name": case.get("name", ""),
                    "time": float(case.get("time") or 0),
                    "failed": problem is not None,
                    "skipped": case.find("skipped") is not None,
                    "reason": reason,
                }


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    title, pattern = sys.argv[1], sys.argv[2]
    every_case = "--hepsi" in sys.argv[3:]
    results = list(cases(pattern))

    print(f"### {title}\n")
    if not results:
        print("Test raporu bulunamadı: aşama testler çalışmadan durmuş olabilir (derleme ya da kod stili hatası).\n")
        return

    failed = [r for r in results if r["failed"]]
    skipped = sum(r["skipped"] for r in results)
    passed = len(results) - len(failed) - skipped
    seconds = sum(r["time"] for r in results)
    print("| Toplam | ✅ Geçti | ❌ Kırıldı | ⏭️ Atlandı | Süre |")
    print("|---|---|---|---|---|")
    print(f"| {len(results)} | {passed} | {len(failed)} | {skipped} | {seconds:.1f} sn |\n")

    if failed:
        print("#### ❌ Kırılan testler\n")
        print("| Sınıf | Test | Neden |")
        print("|---|---|---|")
        for r in failed:
            print(f"| {cell(r['group'])} | {cell(r['name'])} | {cell(r['reason'])} |")
        print()

    if every_case:
        print("| Grup | Test | Sonuç |")
        print("|---|---|---|")
        for r in results:
            mark = "❌" if r["failed"] else ("⏭️" if r["skipped"] else "✅")
            print(f"| {cell(r['group'])} | {cell(r['name'])} | {mark} |")
        print()
        return

    groups = OrderedDict()
    for r in results:
        g = groups.setdefault(r["group"], [0, 0])
        g[1 if r["failed"] else 0] += 1
    print(f"<details><summary>Test sınıfları ({len(groups)})</summary>\n")
    print("| Sınıf | Test | Kırılan |")
    print("|---|---|---|")
    for name, (ok, bad) in groups.items():
        print(f"| {cell(name)} | {ok + bad} | {'❌ ' + str(bad) if bad else '–'} |")
    print("\n</details>\n")


if __name__ == "__main__":
    main()
