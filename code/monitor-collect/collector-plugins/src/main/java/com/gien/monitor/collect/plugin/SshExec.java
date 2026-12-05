package com.gien.monitor.collect.plugin;

import com.gien.monitor.collect.spi.CollectContext;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Shared JSch helper used by the SSH based collectors: opens one session from the task context and
 * runs single exec commands on it. The behaviour is identical to the private helper that used to
 * live inside {@link LinuxSshPlugin}.
 */
@Slf4j
final class SshExec {

    private SshExec() {
    }

    /**
     * Opens an SSH session for the given context.
     *
     * @return the connected session, or {@code null} when no username is configured
     */
    static Connection connect(CollectContext context) throws Exception {
        String user = context.secret("username");
        String password = context.secret("password");
        int port = context.getPort() == null ? 22 : context.getPort();
        if (user == null) {
            return null;
        }
        JSch jsch = new JSch();
        Session session = jsch.getSession(user, context.getTarget(), port);
        session.setPassword(password == null ? "" : password);
        session.setConfig("StrictHostKeyChecking", "no");
        session.setTimeout(context.getTimeoutMs() == null ? 5000 : context.getTimeoutMs());
        session.connect();
        return new Connection(session);
    }

    /** One-shot SSH connection running commands through the "exec" channel. */
    static final class Connection implements AutoCloseable {

        private final Session session;

        Connection(Session session) {
            this.session = session;
        }

        String exec(String command, Integer timeoutMs) throws Exception {
            ChannelExec channel = (ChannelExec) session.openChannel("exec");
            channel.setCommand(command);
            ByteArrayOutputStream error = new ByteArrayOutputStream();
            channel.setErrStream(error);
            InputStream in = channel.getInputStream();
            channel.connect(timeoutMs == null ? 5000 : timeoutMs);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            long deadline = System.currentTimeMillis() + (timeoutMs == null ? 5000 : timeoutMs);
            while (true) {
                while (in.available() > 0) {
                    int read = in.read(buffer);
                    if (read < 0) {
                        break;
                    }
                    out.write(buffer, 0, read);
                }
                if (channel.isClosed()) {
                    if (in.available() > 0) {
                        continue;
                    }
                    break;
                }
                if (System.currentTimeMillis() > deadline) {
                    throw new IllegalStateException("ssh command timeout");
                }
                Thread.sleep(50);
            }
            channel.disconnect();
            String stderr = error.toString(StandardCharsets.UTF_8);
            if (!stderr.isBlank()) {
                log.debug("ssh stderr: {}", stderr.trim());
            }
            return out.toString(StandardCharsets.UTF_8);
        }

        @Override
        public void close() {
            if (session != null && session.isConnected()) {
                session.disconnect();
            }
        }
    }
}