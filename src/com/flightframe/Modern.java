package com.flightframe;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;
import javax.net.ssl.HandshakeCompletedListener;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/**
 * Keeps TLS 1.3 switched on. Before Android 10 the system's web client sets every connection to the versions it knew
 * of, 1.2 at most; these pass everything on to the real socket except that.
 */
final class Modern extends SSLSocketFactory {
    private static final String[] VERSIONS = {"TLSv1.3", "TLSv1.2"};
    private final SSLSocketFactory real;

    Modern(SSLSocketFactory real) { this.real = real; }

    private static Socket wrap(Socket s) {
        ((SSLSocket) s).setEnabledProtocols(VERSIONS);
        return new Wrapped((SSLSocket) s);
    }

    @Override public String[] getDefaultCipherSuites() { return real.getDefaultCipherSuites(); }
    @Override public String[] getSupportedCipherSuites() { return real.getSupportedCipherSuites(); }
    @Override public Socket createSocket() throws IOException { return wrap(real.createSocket()); }
    @Override public Socket createSocket(Socket s, String host, int port, boolean close) throws IOException { return wrap(real.createSocket(s, host, port, close)); }
    @Override public Socket createSocket(String host, int port) throws IOException { return wrap(real.createSocket(host, port)); }
    @Override public Socket createSocket(String host, int port, InetAddress from, int fromPort) throws IOException { return wrap(real.createSocket(host, port, from, fromPort)); }
    @Override public Socket createSocket(InetAddress host, int port) throws IOException { return wrap(real.createSocket(host, port)); }
    @Override public Socket createSocket(InetAddress host, int port, InetAddress from, int fromPort) throws IOException { return wrap(real.createSocket(host, port, from, fromPort)); }

    private static final class Wrapped extends SSLSocket {
        private final SSLSocket s;
        Wrapped(SSLSocket s) { this.s = s; }

        @Override public void setEnabledProtocols(String[] versions) { }  // The point of all this.
        @Override public String[] getEnabledProtocols() { return s.getEnabledProtocols(); }
        @Override public String[] getSupportedProtocols() { return s.getSupportedProtocols(); }
        @Override public String[] getSupportedCipherSuites() { return s.getSupportedCipherSuites(); }
        @Override public String[] getEnabledCipherSuites() { return s.getEnabledCipherSuites(); }
        @Override public void setEnabledCipherSuites(String[] suites) { s.setEnabledCipherSuites(suites); }
        @Override public SSLSession getSession() { return s.getSession(); }
        @Override public SSLParameters getSSLParameters() { return s.getSSLParameters(); }
        @Override public void addHandshakeCompletedListener(HandshakeCompletedListener l) { s.addHandshakeCompletedListener(l); }
        @Override public void removeHandshakeCompletedListener(HandshakeCompletedListener l) { s.removeHandshakeCompletedListener(l); }
        @Override public void startHandshake() throws IOException { s.startHandshake(); }
        @Override public void setUseClientMode(boolean v) { s.setUseClientMode(v); }
        @Override public boolean getUseClientMode() { return s.getUseClientMode(); }
        @Override public void setNeedClientAuth(boolean v) { s.setNeedClientAuth(v); }
        @Override public boolean getNeedClientAuth() { return s.getNeedClientAuth(); }
        @Override public void setWantClientAuth(boolean v) { s.setWantClientAuth(v); }
        @Override public boolean getWantClientAuth() { return s.getWantClientAuth(); }
        @Override public void setEnableSessionCreation(boolean v) { s.setEnableSessionCreation(v); }
        @Override public boolean getEnableSessionCreation() { return s.getEnableSessionCreation(); }

        @Override public void connect(SocketAddress a) throws IOException { s.connect(a); }
        @Override public void connect(SocketAddress a, int timeout) throws IOException { s.connect(a, timeout); }
        @Override public void bind(SocketAddress a) throws IOException { s.bind(a); }
        @Override public InputStream getInputStream() throws IOException { return s.getInputStream(); }
        @Override public OutputStream getOutputStream() throws IOException { return s.getOutputStream(); }
        @Override public void close() throws IOException { s.close(); }
        @Override public void shutdownInput() throws IOException { s.shutdownInput(); }
        @Override public void shutdownOutput() throws IOException { s.shutdownOutput(); }
        @Override public boolean isConnected() { return s.isConnected(); }
        @Override public boolean isBound() { return s.isBound(); }
        @Override public boolean isClosed() { return s.isClosed(); }
        @Override public boolean isInputShutdown() { return s.isInputShutdown(); }
        @Override public boolean isOutputShutdown() { return s.isOutputShutdown(); }
        @Override public void setSoTimeout(int ms) throws SocketException { s.setSoTimeout(ms); }
        @Override public int getSoTimeout() throws SocketException { return s.getSoTimeout(); }
        @Override public void setTcpNoDelay(boolean v) throws SocketException { s.setTcpNoDelay(v); }
        @Override public boolean getTcpNoDelay() throws SocketException { return s.getTcpNoDelay(); }
        @Override public void setKeepAlive(boolean v) throws SocketException { s.setKeepAlive(v); }
        @Override public boolean getKeepAlive() throws SocketException { return s.getKeepAlive(); }
        @Override public void setSoLinger(boolean on, int seconds) throws SocketException { s.setSoLinger(on, seconds); }
        @Override public int getSoLinger() throws SocketException { return s.getSoLinger(); }
        @Override public void setReceiveBufferSize(int n) throws SocketException { s.setReceiveBufferSize(n); }
        @Override public int getReceiveBufferSize() throws SocketException { return s.getReceiveBufferSize(); }
        @Override public void setSendBufferSize(int n) throws SocketException { s.setSendBufferSize(n); }
        @Override public int getSendBufferSize() throws SocketException { return s.getSendBufferSize(); }
        @Override public InetAddress getInetAddress() { return s.getInetAddress(); }
        @Override public InetAddress getLocalAddress() { return s.getLocalAddress(); }
        @Override public SocketAddress getRemoteSocketAddress() { return s.getRemoteSocketAddress(); }
        @Override public SocketAddress getLocalSocketAddress() { return s.getLocalSocketAddress(); }
        @Override public int getPort() { return s.getPort(); }
        @Override public int getLocalPort() { return s.getLocalPort(); }
        @Override public String toString() { return s.toString(); }
    }
}
