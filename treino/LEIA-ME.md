# Ajuste fino do modelo do Jarvis

Objetivo: ensinar um modelo pequeno a responder no **seu** jeito e a seguir o formato das suas ferramentas, com exemplos **seus**, aprovados por você, tudo no seu computador.

> **Estado honesto:** a coleta de exemplos (no Jarvis) e o `preparar.py` foram testados. O `treinar.py` **nunca foi executado** (não há placa de vídeo no ambiente de desenvolvimento): pode precisar de ajuste de versões. E ajuste fino molda **estilo e formato**; não deixa o modelo "inteligente como um modelo grande" e não é bom para ensinar fatos (para fatos, use a memória e a pesquisa que o Jarvis já tem).

## 1. Juntar exemplos (no Jarvis)

Converse normalmente. Depois de uma resposta:
- Se estava **boa**: clique em **"✓ boa"** debaixo dela, ou diga *"essa resposta foi boa"*.
- Se estava **errada**: clique em **"✎ corrigir"** e escreva a resposta certa, ou diga *"a resposta certa seria: ..."* / *"errado, o certo é ..."*. Esse texto vira o exemplo.

O Jarvis diz quantos exemplos você já tem e avisa quando chegar a 200.

Nada é guardado sem você mandar (treinar com as respostas erradas do próprio modelo só as reforçaria). Os exemplos ficam em `data/privado/treino.jsonl`, só no seu computador. Aí vão dados pessoais: **não envie esse arquivo para serviços externos** (nem para o Google Colab).

Meta: **200 a 500** bons exemplos para estilo e formato. Poucos exemplos limpos valem mais que muitos ruins. Misture assuntos; evite dezenas de exemplos quase iguais.

## 2. Preparar

```
python treino/preparar.py
```

Tira duplicados, separa 90% para treino e 10% para validação em `treino/dados/` e avisa se há poucos exemplos.

## 3. Treinar (placa de 8 GB)

```
pip install unsloth
python treino/treinar.py
```

- O padrão é o **Qwen3-4B** em QLoRA de 4 bits, o que deveria caber na sua placa de 8 GB (não medi). O 8B costuma pedir de 8 a 10 GB só para treinar, então tende a não caber com o Windows usando parte da placa.
- Feche o Jarvis, o Ollama e o navegador antes: o treino precisa da placa inteira.
- Acompanhe a `loss` de validação: se a de treino cai e a de validação sobe, é sobreajuste (use menos épocas ou mais exemplos). Se a loss dá saltos, baixe a taxa de aprendizado (`2e-4` para `5e-5` em `treinar.py`).
- A configuração (rank 16, alpha 32, taxa 2e-4, 2 épocas, lote 2 com acúmulo 4) é o ponto de partida comum para este tamanho de dados.

## 4. Usar no Ollama

O `treinar.py` gera um arquivo `.gguf` em `treino/saida/gguf/`. Crie um `Modelfile` ao lado dele:

```
FROM ./nome-do-arquivo.gguf
```

e rode `ollama create jarvis-meu -f Modelfile`. Se o Unsloth gerar um `Modelfile` pronto, use o dele (ele já traz o modelo de conversa correto). Depois use `JARVIS_OLLAMA_MODEL=jarvis-meu`. O Jarvis só aciona o `/no_think` para modelos que começam com `qwen3`, então chame o seu de `qwen3-jarvis` para manter esse comportamento.

## 5. Conferir se melhorou

Separe 10 a 20 perguntas que **não** estão nos exemplos e compare as respostas do modelo novo com as do `qwen3:8b`. Se piorou em conversa geral (esquece o que sabia), treine com menos épocas ou misture exemplos de conversa comum.
