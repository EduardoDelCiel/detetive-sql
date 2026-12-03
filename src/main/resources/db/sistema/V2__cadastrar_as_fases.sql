-- As 4 fases do caso "O sumiço do troféu", como em docs/planejamento/02-fases.md.
-- resposta_hash é o SHA-256 da forma canônica da resposta certa.

INSERT INTO fases (numero, titulo, conceito, pista, tabelas, tipo_resposta, resposta_lista, resposta_hash) VALUES
(1, 'A porta que lembra de tudo', 'WHERE',
'Na ronda das 22h, o Pato de Ouro estava no pedestal. Na ronda das 23h, tinha sumido. A fechadura da Sala do Troféu registra todo crachá que encosta na porta, até quem foi barrado. Quais crachás entraram de verdade na sala entre 22h e 23h da sexta-feira, 13/11/2026?

Responda com os códigos dos crachás, separados por vírgula.

Dica: os nomes dos locais têm acento. Veja como estão escritos com SELECT DISTINCT local FROM acessos;',
ARRAY['acessos'], 'cracha', true,
'34b172a5ec67b342f1b9322d9b5cc9869f2357fb0fd37cad0ea1d5e281402c82'),

(2, 'Cada um com sua versão', 'JOIN',
'Crachá não é pessoa. Descubra de quem é cada crachá da fase anterior e leia o que essas pessoas contaram à segurança. Um desses crachás não estava com o dono naquela noite. De quem é o crachá que o ladrão usou?

Responda com o nome completo do dono do crachá.',
ARRAY['acessos', 'pessoas', 'depoimentos'], 'nome', false,
'05288a67cd66515fb5d547860ef85eac8cd7708b71102f42b83c2bbc2aad8460'),

(3, 'A mochila verde-limão', 'Datas e subconsultas',
'Às 22h50, uma testemunha cruzou com alguém carregando uma mochila recém-comprada perto da Sala do Troféu. Encontre o depoimento dela. Quem pode ter comprado aquela mochila e também estava no refeitório quando o crachá do Otávio sumiu?

Responda com os nomes completos, separados por vírgula.',
ARRAY['acessos', 'pessoas', 'depoimentos', 'compras'], 'nome', true,
'b51b019d947e5d9b5e23c8019715801e0f3e93a81cdab38315e8d2c355fee9db'),

(4, 'Quem rondava o pato', 'GROUP BY',
'Quem planeja um furto costuma visitar o local antes. Entre os suspeitos que sobraram, quem esteve mais vezes na Sala do Troféu durante a semana do evento?

Responda com o nome completo do culpado.',
ARRAY['acessos', 'pessoas', 'depoimentos', 'compras'], 'nome', false,
'ff1a3856fd838ebf9833487883aff2cf38cd2cad162acc2951545602e8d0692e');
