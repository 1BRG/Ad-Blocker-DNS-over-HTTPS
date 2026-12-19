package org.example.cache;

import org.example.cache.DnsCache;
import org.example.core.DnsRecord;
import org.example.logging.CacheLogger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class DnsCacheTest {

    private String domain = "google.com";

    @Mock
    private CacheLogger logger;

    @InjectMocks
    private DnsCache dohCache;

    @Test
    void getRecords_NotCachedDomain_ShouldReturnNull()
    {
        List<DnsRecord> result = dohCache.getRecords(domain, DnsRecord.RecordType.A);

        assertNull(result);
        String expectedLog = String.format("[MISS] %s (%s).", domain, DnsRecord.RecordType.A);
        verify(logger, times(1)).log(expectedLog);
    }

    @Test
    void getRecords_DomainAlreadyInCacheAndNotExpired_ShouldReturnDnsRecords() throws UnknownHostException {
        List<DnsRecord> records = List.of(new DnsRecord(InetAddress.getByName("8.8.8.8"), DnsRecord.RecordType.A, 5), new DnsRecord(InetAddress.getByName("9.9.9.9"), DnsRecord.RecordType.A, 5));
        dohCache.putRecords(domain, DnsRecord.RecordType.A, records);

        List<DnsRecord> result = dohCache.getRecords(domain, DnsRecord.RecordType.A);

        assertEquals(records, result);
        String expectedLog = String.format("[HIT] %s (%s). Returning %d records.", domain, DnsRecord.RecordType.A, records.size());
    }

    @Test
    void getRecords_DomainIsAlreadyInCacheButExpired_ShouldReturnNull() throws UnknownHostException {
        List<DnsRecord> records = List.of(new DnsRecord(InetAddress.getByName("8.8.8.8"), DnsRecord.RecordType.A, 0), new DnsRecord(InetAddress.getByName("9.9.9.9"), DnsRecord.RecordType.AAAA, 0));
        dohCache.putRecords(domain, DnsRecord.RecordType.A, records);

        List<DnsRecord> result = dohCache.getRecords(domain, DnsRecord.RecordType.A);

        assertNull(result);
        String expectedLog = String.format("[EXPIRED] %s (%s).", domain, DnsRecord.RecordType.A);
    }

    @Test
    void putRecords_EmptyList_ShouldNotBeCached()
    {
        dohCache.putRecords(domain, DnsRecord.RecordType.AAAA, List.of());

        assertNull(dohCache.getRecords(domain, DnsRecord.RecordType.AAAA));
    }

    @Test
    void getRecords_FreshEntryStoredDuringEviction_ShouldKeepFreshEntry() throws UnknownHostException {
        List<DnsRecord> expired = List.of(new DnsRecord(InetAddress.getByName("8.8.8.8"), DnsRecord.RecordType.A, 0));
        List<DnsRecord> fresh = List.of(new DnsRecord(InetAddress.getByName("9.9.9.9"), DnsRecord.RecordType.A, 300));
        dohCache.putRecords(domain, DnsRecord.RecordType.A, expired);
        // The [EXPIRED] log runs just before the removal, so it stands in for another thread
        doAnswer(call -> {
            dohCache.putRecords(domain, DnsRecord.RecordType.A, fresh);
            return null;
        }).when(logger).log(startsWith("[EXPIRED]"));

        assertNull(dohCache.getRecords(domain, DnsRecord.RecordType.A));

        assertEquals(fresh, dohCache.getRecords(domain, DnsRecord.RecordType.A));
    }
}
