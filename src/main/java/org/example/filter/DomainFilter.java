package org.example.filter;

import org.example.core.DnsRecord;
import org.example.provider.BlocklistProvider;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public class DomainFilter {
    private final BlocklistProvider blocklistProvider;
    volatile private Set<String> blockList;

    public DomainFilter(BlocklistProvider blocklistProvider)
    {
        this.blocklistProvider = blocklistProvider;
        this.blockList = loadBlockList();
    }

    public boolean isBlocked(String domain)
    {
        // Checks the domain and then each parent: x.ads.com -> ads.com -> com
        String candidate = normalize(domain);
        while (!blockList.contains(candidate)) {
            int dot = candidate.indexOf('.');
            if (dot < 0) {
                return false;
            }
            candidate = candidate.substring(dot + 1);
        }
        return true;
    }

    public void reloadBlockList()
    {
        try {
            Set<String> newBlockList = loadBlockList();

            this.blockList = newBlockList;
        }
        catch (Exception ignored)
        {
        }

    }

    private Set<String> loadBlockList()
    {
        return blocklistProvider.loadBlockedDomains().stream().map(DomainFilter::normalize).collect(Collectors.toSet());
    }

    private static String normalize(String domain)
    {
        String lower = domain.toLowerCase(Locale.ROOT);
        return lower.endsWith(".") ? lower.substring(0, lower.length() - 1) : lower;
    }

}
