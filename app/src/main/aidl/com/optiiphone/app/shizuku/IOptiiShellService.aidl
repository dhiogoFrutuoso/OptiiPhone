package com.optiiphone.app.shizuku;

interface IOptiiShellService {
    String runShellCommand(in String[] argv);
    void destroy();
}
