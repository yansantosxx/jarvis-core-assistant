"""Prepara os exemplos que o Jarvis guardou (data/privado/treino.jsonl) para o ajuste fino.

Uso:  python treino/preparar.py [data/privado/treino.jsonl] [--saida treino/dados]

- tira duplicados (mesma pergunta: vale o exemplo mais recente, que costuma ser a correção);
- descarta exemplos curtos demais;
- separa 90% para treino e 10% para validação (sempre do mesmo jeito: semente fixa);
- avisa quando há poucos exemplos.
Tudo local: nada é enviado para fora do computador.
"""
import argparse
import json
import random
import sys
from pathlib import Path

MINIMO_RECOMENDADO = 200


def ler(arquivo: Path):
    exemplos = []
    for numero, linha in enumerate(arquivo.read_text(encoding="utf-8").splitlines(), 1):
        if not linha.strip():
            continue
        try:
            item = json.loads(linha)
            msgs = item["messages"]
            if [m["role"] for m in msgs] != ["user", "assistant"]:
                raise ValueError("esperava user + assistant")
            pergunta, resposta = msgs[0]["content"].strip(), msgs[1]["content"].strip()
        except (ValueError, KeyError, TypeError) as erro:
            print(f"linha {numero} ignorada: {erro}", file=sys.stderr)
            continue
        if len(pergunta) < 4 or not resposta:   # a resposta certa pode ser curta: "391"
            continue
        exemplos.append({"pergunta": pergunta, "resposta": resposta, "origem": item.get("origem", "boa")})
    return exemplos


def sem_duplicados(exemplos):
    por_pergunta = {}
    for e in exemplos:           # o último vence
        por_pergunta[e["pergunta"].lower()] = e
    return list(por_pergunta.values())


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("entrada", nargs="?", default="data/privado/treino.jsonl")
    ap.add_argument("--saida", default="treino/dados")
    args = ap.parse_args()

    entrada = Path(args.entrada)
    if not entrada.is_file():
        sys.exit(f"Não achei {entrada}. Converse com o Jarvis e diga 'essa resposta foi boa' ou 'a resposta certa seria: ...'.")
    exemplos = sem_duplicados(ler(entrada))
    if not exemplos:
        sys.exit("Nenhum exemplo válido.")
    random.Random(3407).shuffle(exemplos)
    corte = max(1, int(len(exemplos) * 0.9)) if len(exemplos) > 1 else 1
    treino, validacao = exemplos[:corte], exemplos[corte:]

    saida = Path(args.saida)
    saida.mkdir(parents=True, exist_ok=True)
    for nome, lista in (("treino.jsonl", treino), ("validacao.jsonl", validacao)):
        with (saida / nome).open("w", encoding="utf-8") as f:
            for e in lista:
                f.write(json.dumps({"messages": [{"role": "user", "content": e["pergunta"]},
                                                  {"role": "assistant", "content": e["resposta"]}]},
                                   ensure_ascii=False) + "\n")
    print(f"{len(exemplos)} exemplos únicos: {len(treino)} para treino, {len(validacao)} para validação, em {saida}/")
    if len(exemplos) < MINIMO_RECOMENDADO:
        print(f"Atenção: o ideal são pelo menos {MINIMO_RECOMENDADO} bons exemplos; com {len(exemplos)} o ganho tende a ser pequeno.")


if __name__ == "__main__":
    main()
