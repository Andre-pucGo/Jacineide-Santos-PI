package seguranca;

import javax.net.ssl.*;
import java.io.FileInputStream;
import java.security.KeyStore;

public final class ConfiguracaoTLS {
    private static final String[] PROTOCOLOS_SEGUROS = {"TLSv1.3", "TLSv1.2"};

    private ConfiguracaoTLS() {
    }

    public static SSLServerSocket criarServidorTLS(int porta, String caminhoKeystore, char[] senha) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (FileInputStream fis = new FileInputStream(caminhoKeystore)) {
            ks.load(fis, senha);
        }

        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, senha);

        SSLContext contexto = SSLContext.getInstance("TLS");
        contexto.init(kmf.getKeyManagers(), null, null);

        SSLServerSocketFactory factory = contexto.getServerSocketFactory();
        SSLServerSocket servidor = (SSLServerSocket) factory.createServerSocket(porta);
        servidor.setEnabledProtocols(PROTOCOLOS_SEGUROS);
        return servidor;
    }

    public static SSLSocket criarClienteTLS(String host, int porta, String caminhoTruststore, char[] senha) throws Exception {
        KeyStore ts = KeyStore.getInstance("PKCS12");
        try (FileInputStream fis = new FileInputStream(caminhoTruststore)) {
            ts.load(fis, senha);
        }

        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ts);

        SSLContext contexto = SSLContext.getInstance("TLS");
        contexto.init(null, tmf.getTrustManagers(), null);

        SSLSocketFactory factory = contexto.getSocketFactory();
        SSLSocket socket = (SSLSocket) factory.createSocket(host, porta);
        socket.setEnabledProtocols(PROTOCOLOS_SEGUROS);
        socket.startHandshake();
        return socket;
    }
}