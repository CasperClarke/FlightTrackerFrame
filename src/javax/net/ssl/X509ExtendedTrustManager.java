package javax.net.ssl;

import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;

/** Android has this from version 7. The TLS library mentions it, so Android 6 needs a copy; later versions use their own. */
public abstract class X509ExtendedTrustManager implements X509TrustManager {
    public abstract void checkClientTrusted(X509Certificate[] chain, String type, Socket socket) throws CertificateException;
    public abstract void checkServerTrusted(X509Certificate[] chain, String type, Socket socket) throws CertificateException;
    public abstract void checkClientTrusted(X509Certificate[] chain, String type, SSLEngine engine) throws CertificateException;
    public abstract void checkServerTrusted(X509Certificate[] chain, String type, SSLEngine engine) throws CertificateException;
}
