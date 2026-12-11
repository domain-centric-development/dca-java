package dev.domaincentric.dca.archunit.fixtures.outside.bad.ledger.domain;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URL;

/**
 * Starts a process, writes to the standard output and asks the network - a URL's equals resolves
 * its host.
 */
public class Audit {
  public void record(String entry) throws IOException {
    new ProcessBuilder("logger", entry).start();
    Runtime.getRuntime().exec(new String[] {"logger", entry});
    System.out.println(entry + InetAddress.getLocalHost());
  }

  public boolean sameSource(URL one, URL other) {
    return one.equals(other);
  }
}
