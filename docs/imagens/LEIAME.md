# Imagens do README

Estas imagens são **renderizações**, não capturas de tela do JavaFX:

- O plasma (a esfera, os anéis e as faíscas) é desenhado pelo mesmo motor do aplicativo, `PlasmaEngine`.
- A moldura da janela (painel de interruptores, chat, botões) é uma composição em Java2D que imita o layout
  do `main.fxml` e do `jarvis.css`. A aparência real no JavaFX pode diferir em detalhes (fontes, sombras).

## Como regenerar

Depois de `mvn test-compile`, na raiz do projeto:

```bash
java -Djava.awt.headless=true -cp target/classes:target/test-classes \
  com.jarvis.docs.GeradorDeImagensDoReadme docs/imagens quadros
```

No Windows, troque `:` por `;` no `-cp`. O terceiro argumento (`quadros`) é opcional: gera os quadros do GIF.
Para montar o `plasma-animado.gif` a partir deles (precisa do [ffmpeg](https://ffmpeg.org)):

```bash
ffmpeg -framerate 20 -i quadros/quadro_%03d.png \
  -vf "split[a][b];[a]palettegen=max_colors=128:stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=5" \
  docs/imagens/plasma-animado.gif
```
