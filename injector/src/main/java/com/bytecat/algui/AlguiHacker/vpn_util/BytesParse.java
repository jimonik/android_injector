package com.bytecat.algui.AlguiHacker.vpn_util;

import com.bytecat.algui.service.InjectVpnService;

import org.pcap4j.packet.IpPacket;
import org.pcap4j.packet.IpSelector;
import org.pcap4j.packet.Packet;
import org.pcap4j.packet.TcpPacket;
import org.pcap4j.packet.UdpPacket;
import org.pcap4j.packet.namednumber.IpNumber;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;

public class BytesParse implements Runnable {

    private final BlockingQueue<byte[]> queue = new LinkedBlockingQueue<>();
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final InjectVpnService myVpnService;
    private final Map<String, Parse> connectionMap = new ConcurrentHashMap<>();


    public BytesParse(InjectVpnService myVpnService) {
        this.myVpnService = myVpnService;
    }

    @Override
    public void run() {
        executor.submit(() -> {
            try (FileInputStream fileInputStream = new FileInputStream(myVpnService.descriptor.getFileDescriptor())) {
                byte[] bt = new byte[1024 * 20];
                int len;
                while ((len = fileInputStream.read(bt)) != -1) {
                    if (len == 0) continue;
                    parseData(bt, len);
                }
            } catch (Exception ignored) {
            }
        });
        executor.submit(() -> {
            try (FileOutputStream fileOutputStream = new FileOutputStream(myVpnService.descriptor.getFileDescriptor())) {
                while (!Thread.interrupted()) {
                    byte[] take = queue.take();
                    fileOutputStream.write(take);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    private void parseData(byte[] data, int len) {
        try {
            Packet packet = IpSelector.newPacket(data, 0, len);
            if (packet instanceof IpPacket ) {
                IpPacket ipPacket = (IpPacket) packet;
                String key = getKey(ipPacket);
                if (key == null) return;
                if (!connectionMap.containsKey(key)) {
                    if (ipPacket.getHeader().getProtocol() == IpNumber.TCP) {
                        connectionMap.putIfAbsent(key, new TcpConnect(myVpnService, this));
                    } else if (ipPacket.getHeader().getProtocol() == IpNumber.UDP) {
                        connectionMap.putIfAbsent(key, new UdpConnect(myVpnService, this, ipPacket));
                    }
                }
                Parse parse = connectionMap.get(key);
                if (parse != null) {
                    parse.parseIpPacket(ipPacket);
                }
            }
        } catch (Exception e) {
            System.out.println("ReadData parseData 解析包异常: " + e.getMessage());
        }
    }

    public String getKey(IpPacket ipPacket) {
        Packet payload = ipPacket.getPayload();
        if (payload instanceof TcpPacket) {
            TcpPacket tcpPacket = (TcpPacket) payload;
            return "tcp:" +ipPacket.getHeader().getSrcAddr()+":"+ tcpPacket.getHeader().getSrcPort().valueAsInt();
        } else if (payload instanceof UdpPacket ) {
            UdpPacket udpPacket = (UdpPacket) payload;
            return "udp:" +ipPacket.getHeader().getSrcAddr()+":"+ udpPacket.getHeader().getSrcPort().valueAsInt();
        } else {
            return null;
        }
    }

    public void removeKey(IpPacket ipPacket) {
        String key = getKey(ipPacket);
        if (key != null) {
            connectionMap.remove(key);
        }
    }

    public void pushData(byte[] data) {
        queue.offer(data);
    }

    interface Parse {
        void parseIpPacket(IpPacket ipPacket);
    }
}
