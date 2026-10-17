"""Ajuste fino (QLoRA) de um modelo pequeno com os exemplos do Jarvis, usando o Unsloth.

ATENÇÃO: este script NÃO foi executado por quem o escreveu (o ambiente de desenvolvimento não tem placa de vídeo).
Os nomes de parâmetros seguem a documentação do Unsloth/TRL que eu conhecia; se a sua versão reclamar de algum argumento,
mande a mensagem de erro.

Uso:  python treino/treinar.py [--modelo unsloth/Qwen3-4B-unsloth-bnb-4bit] [--epocas 2]

Boas práticas já aplicadas: QLoRA 4 bits (cabe em placa pequena), rank 16, alpha 32, taxa 2e-4, poucas épocas,
validação separada para ver sobreajuste, e a verificação do formato antes de gastar tempo treinando.
"""
import argparse
import json
from pathlib import Path


def carregar(caminho: Path):
    return [json.loads(l) for l in caminho.read_text(encoding="utf-8").splitlines() if l.strip()]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--modelo", default="unsloth/Qwen3-4B-unsloth-bnb-4bit",
                    help="4B cabe numa placa de 8 GB; o 8B (unsloth/Qwen3-8B-unsloth-bnb-4bit) pode não caber")
    ap.add_argument("--dados", default="treino/dados")
    ap.add_argument("--saida", default="treino/saida")
    ap.add_argument("--epocas", type=float, default=2)
    ap.add_argument("--contexto", type=int, default=1024, help="tokens por exemplo; menor usa menos memória")
    args = ap.parse_args()

    dados = Path(args.dados)
    treino = carregar(dados / "treino.jsonl")
    validacao = carregar(dados / "validacao.jsonl") if (dados / "validacao.jsonl").is_file() else []
    if len(treino) < 20:
        raise SystemExit(f"Só {len(treino)} exemplos de treino: junte mais antes de treinar (ideal: 200 a 500).")

    from unsloth import FastLanguageModel   # importa o unsloth antes do trl/transformers
    from datasets import Dataset
    from trl import SFTConfig, SFTTrainer

    modelo, tokenizador = FastLanguageModel.from_pretrained(
        model_name=args.modelo, max_seq_length=args.contexto, load_in_4bit=True)
    modelo = FastLanguageModel.get_peft_model(
        modelo, r=16, lora_alpha=32, lora_dropout=0, bias="none",
        target_modules=["q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj"],
        use_gradient_checkpointing="unsloth", random_state=3407)

    def para_texto(item):
        return {"text": tokenizador.apply_chat_template(item["messages"], tokenize=False, add_generation_prompt=False)}

    ds_treino = Dataset.from_list(treino).map(para_texto)
    ds_validacao = Dataset.from_list(validacao).map(para_texto) if validacao else None
    print("Exemplo formatado (confira se o formato parece certo):\n", ds_treino[0]["text"][:600])

    configuracao = SFTConfig(
        output_dir=args.saida, dataset_text_field="text", max_seq_length=args.contexto,
        per_device_train_batch_size=2, gradient_accumulation_steps=4, warmup_steps=5,
        num_train_epochs=args.epocas, learning_rate=2e-4, optim="adamw_8bit", weight_decay=0.01,
        lr_scheduler_type="linear", logging_steps=5, seed=3407, report_to="none",
        eval_strategy="steps" if ds_validacao is not None else "no", eval_steps=20)
    SFTTrainer(model=modelo, tokenizer=tokenizador, train_dataset=ds_treino, eval_dataset=ds_validacao,
               args=configuracao).train()

    adaptador = Path(args.saida) / "adaptador"
    modelo.save_pretrained(str(adaptador))
    tokenizador.save_pretrained(str(adaptador))
    print(f"Adaptador salvo em {adaptador}. Para usar no Ollama, converta para GGUF (veja treino/LEIA-ME.md).")
    gguf = Path(args.saida) / "gguf"
    modelo.save_pretrained_gguf(str(gguf), tokenizador, quantization_method="q4_k_m")
    print(f"GGUF gerado em {gguf}.")


if __name__ == "__main__":
    main()
