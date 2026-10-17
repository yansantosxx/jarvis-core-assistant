# Imagens do README

Nenhuma delas é captura de tela do JavaFX (que nunca foi aberto no ambiente de desenvolvimento):

- `plasma-modos.png`, `interface-*.png`: o plasma é desenhado pelo mesmo motor do aplicativo, `PlasmaVivo`; a moldura (frase de orientação, balões, barra de prompt, menu) é uma composição em Java2D que imita o layout do `main.fxml`. A aparência real no JavaFX pode diferir em detalhes (fontes, sombras).
- `arquitetura.png`, `fluxo-de-voz.png`, `agentes.png`, `ajuste-fino.png`: diagramas do código como ele está, gerados por `docs/gerar_diagramas.py` (matplotlib).
- `antigas/`: imagens do visual anterior (esfera de plasma e buraco negro), guardadas só como histórico.

## Como regenerar

Plasma e janelas (depois de `mvn test-compile`, na raiz do projeto; no Windows troque `:` por `;`):

```bash
java -Djava.awt.headless=true -cp target/classes:target/test-classes \
  com.jarvis.docs.GeradorDeImagensAtuais docs/imagens
```

Diagramas (precisa de `pip install matplotlib`):

```bash
python docs/gerar_diagramas.py docs/imagens
```
