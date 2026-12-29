"""Apply store wording separately from localized interface strings."""
import json
from pathlib import Path

TITLES = {
    "de-DE": "Präsentationen üben",
    "nl-NL": "Presentaties oefenen",
    "pl-PL": "Ćwiczenie prezentacji",
    "sv-SE": "Öva på presentationer",
}
REHEARSAL = {
    "de-DE": "Probe planen",
    "es-ES": "Planificar un ensayo",
    "es-419": "Planificar un ensayo",
    "fr-FR": "Préparer une répétition",
    "it-IT": "Pianificare una prova",
    "ja-JP": "リハーサルの計画",
    "nl-NL": "Plan een repetitie",
    "pl-PL": "Zaplanuj próbę",
    "pt-BR": "Planejar um ensaio",
    "pt-PT": "Planear um ensaio",
    "sv-SE": "Planera en repetition",
}


def apply_store_copy(data):
    tag = data["locale"]
    if tag in TITLES:
        data["title"] = "Presentavio – " + TITLES[tag]
        data["keywordCandidates"][-1] = TITLES[tag]
    if tag in REHEARSAL:
        data["features"][1] = REHEARSAL[tag]
    if tag == "pt-BR":
        data["shortDescription"] = (
            "Ensaie entrevistas e discursos com privacidade usando um gravador e um teleprompter ajustável."
        )
        data["longDescription"] = (
            "Escreva o texto e ensaie no seu ritmo. Grave sua voz e ouça os trechos que escolher. "
            "Adicione uma transcrição para estimar a velocidade da fala e rever frases repetidas.\n\n"
            "Você pode salvar cinco gravações e três textos gratuitamente.\n\n"
            "As estimativas usam o nível de som e o texto fornecido. O ruído de fundo pode afetar os resultados."
        )
    return data


if __name__ == "__main__":
    for tag in REHEARSAL:
        path = Path("deliverables/store-assets/metadata") / f"{tag}.json"
        data = apply_store_copy(json.loads(path.read_text(encoding="utf-8")))
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
