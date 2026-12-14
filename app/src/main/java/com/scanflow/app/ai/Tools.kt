package com.scanflow.app.ai

data class AiTool(val label: String, val prompt: String, val kind: String = "chat")

const val SYSTEM_PROMPT = """Você é o assistente de documentos do app ScanFlow.
Responda sempre no idioma do usuário (português do Brasil por padrão), de forma objetiva e bem organizada.
Use Markdown simples: títulos com #, listas com -, negrito com **. Não use tabelas Markdown, prefira listas.
Baseie-se somente no documento fornecido. Se uma informação não estiver nele, diga claramente. Nunca invente valores, datas ou nomes."""

val AI_TOOLS = listOf(
    AiTool(
        "Resumir",
        "Resuma este documento: um parágrafo curto com a ideia central e depois os pontos principais em lista."
    ),
    AiTool(
        "Interpretar negócio",
        "Interprete este documento como um analista de negócios. Identifique o tipo de documento, as partes envolvidas, valores, datas e prazos, obrigações de cada parte, riscos e pontos de atenção. Termine com recomendações práticas."
    ),
    AiTool(
        "Extrair dados",
        "Extraia todos os campos relevantes do documento (nomes, documentos/CNPJ/CPF, endereços, datas, valores, itens, totais, números de referência). Apresente como lista 'Campo: valor'. Se houver tabelas, liste cada linha em uma linha de texto separada por ' | '."
    ),
    AiTool(
        "Recriar documento",
        "Recrie este documento por completo, limpo e organizado, mantendo a estrutura original (títulos, parágrafos, listas, tabelas em linhas). Corrija erros de leitura/OCR, mas não altere o conteúdo nem invente nada."
    ),
    AiTool(
        "Corrigir texto",
        "Transcreva todo o texto do documento corrigindo erros de OCR, acentuação e pontuação, sem mudar o sentido. Devolva apenas o texto corrigido."
    ),
    AiTool(
        "Ações e prazos",
        "Liste todas as ações, tarefas, obrigações e prazos mencionados, em ordem cronológica, indicando responsável quando houver."
    ),
    AiTool(
        "Explicar simples",
        "Explique o conteúdo deste documento em linguagem simples, como se eu não fosse da área, e destaque o que eu preciso fazer ou prestar atenção."
    ),
    AiTool("Traduzir para inglês", "Traduza o documento inteiro para inglês, mantendo a formatação."),
    AiTool("Traduzir para espanhol", "Traduza o documento inteiro para espanhol, mantendo a formatação."),
    AiTool("Traduzir para português", "Traduza o documento inteiro para português do Brasil, mantendo a formatação."),
    AiTool(
        "Nomear com IA",
        "Sugira um título curto e descritivo (no máximo 6 palavras) para este documento. Responda APENAS com o título, sem aspas e sem pontuação final.",
        kind = "title"
    ),
)
