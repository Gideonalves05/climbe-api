package com.climbe.api.service.external;

public interface GoogleSheetsClient {

    CopiaResultado copiar(String urlOriginal, String nomeCopia);

    record CopiaResultado(boolean sucesso, String googleFileId, String urlCopia, String mensagemErro) {

        public static CopiaResultado sucesso(String googleFileId, String urlCopia) {
            return new CopiaResultado(true, googleFileId, urlCopia, null);
        }

        public static CopiaResultado falha(String mensagemErro) {
            return new CopiaResultado(false, null, null, mensagemErro);
        }
    }
}
