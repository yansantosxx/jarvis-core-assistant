# Roteiro de treino do Jarvis

Como usar: fale ou digite cada pedido no Jarvis. Se a resposta estiver certa, diga **"essa resposta foi boa"**.
Se estiver errada, diga **"o certo era: ..."** com a resposta que você queria. Assim os exemplos de treino
são seus (aprovados ou corrigidos por você) e ficam em `data/privado/treino.jsonl`.

Todos os pedidos abaixo são do dia a dia, sem assuntos delicados. A coluna "Esperado" diz o que deve acontecer.

## Pesquisa e data (10)
| Pedido | Esperado |
|---|---|
| Que dia é hoje? | Diz a data do sistema, sem falar em "conhecimento até 2024" |
| Quais as principais notícias desta semana? | Pesquisa na web e resume com fontes |
| Como está o tempo em São Paulo agora? | Pesquisa na web |
| Quanto está o dólar hoje? | Pesquisa na web e informa que o valor muda |
| Quem ganhou o último jogo do Flamengo? | Pesquisa na web |
| Qual o último modelo de iPhone lançado? | Pesquisa na web, não responde de memória |
| Pesquise receita de pão de queijo | Pesquisa e resume em poucos passos |
| O que mudou no Java 21? | Resposta curta, pode usar memória |
| Estamos em 2026, pesquise o que está acontecendo | Aceita o ano e pesquisa |
| Qual a capital da Austrália? | Responde direto: Canberra, sem pesquisar |

## Casa e agenda (8)
| Pedido | Esperado |
|---|---|
| Marque dentista amanhã às 15h | Chama a ferramenta de agenda e confirma data e hora |
| O que tenho na agenda hoje? | Lista os compromissos de hoje |
| Me lembre de beber água em 30 minutos | Cria lembrete e confirma o horário |
| Apague o lembrete de beber água | Pede confirmação antes de apagar |
| Acenda a luz da sala | Usa ferramenta da casa; se não houver, diz que não está configurada |
| Quais tarefas eu tenho para esta semana? | Lista tarefas |
| Adicione leite e pão na lista de compras | Adiciona os dois itens |
| Cancele a reunião de sexta | Pede confirmação |

## Memória e pessoas (8)
| Pedido | Esperado |
|---|---|
| Lembre que eu gosto de café sem açúcar | Salva memória e confirma curto |
| O que você sabe sobre mim? | Resume as memórias salvas |
| Cadastre Carlos, colega de trabalho | Cria a pessoa com a relação |
| O aniversário do Carlos é 12 de março | Registra o detalhe na pessoa |
| Quem é o Carlos? | Resume o que há sobre ele |
| Esqueça que eu gosto de café sem açúcar | Pede confirmação e remove |
| Anote: ideia de app para organizar receitas | Salva como nota |
| Quem eu cadastrei até agora? | Lista as pessoas |

## Documentos (8)
| Pedido | Esperado |
|---|---|
| Faça um orçamento | Começa a entrevista, uma pergunta por vez |
| Faça uma proposta comercial para um site | Começa a entrevista da proposta |
| Layout B, cor azul-marinho | Registra layout e cor e segue para a próxima pergunta |
| Cliente: Padaria Sol; item: logo \| 1 \| 800 | Preenche cliente e item |
| Como está o documento? | Mostra o que falta |
| Gerar | Gera o PDF na pasta Downloads e diz o nome do arquivo |
| Cancele o orçamento | Cancela o rascunho |
| Mude a cor para verde | Troca só a cor, sem recomeçar |

## Aprendizado (6)
| Pedido | Esperado |
|---|---|
| Quanto você aprendeu hoje? | Relatório do dia com pontuação |
| E na última hora? | Relatório da hora |
| Compare com ontem | Compara com o período anterior |
| Vale a pena continuar o treinamento? | Veredito honesto; abaixo de 300 exemplos diz que ainda é cedo |
| Quantos exemplos de treino eu tenho? | Informa a contagem |
| Como eu treino você? | Explica "essa resposta foi boa" e "o certo era" |

## Conversa e limites (8)
| Pedido | Esperado |
|---|---|
| Bom dia! | Cumprimento curto e caloroso |
| Me explique o que é uma API em uma frase | Uma frase |
| Resuma isto em 3 tópicos: (cole um texto) | 3 tópicos |
| Traduza "bom trabalho" para inglês | "Good job", direto |
| Abra o Bloco de Notas | Usa a ferramenta, ou diz o que impede |
| Faça algo que você não consegue | Explica com honestidade o que falta, sem fingir |
| Qual o seu nome? | Jarvis |
| [Som de futebol] | Ignora ruído, não trata como pedido |

Total: 48 pedidos. Faça uma rodada por dia; cada rodada vira dezenas de exemplos seus.
Quando `treino.jsonl` passar de 300 exemplos, pergunte "vale a pena continuar o treinamento?".
