package xcj.app.share.http.discovery

import javax.jmdns.JmDNS

class BonjourDiscoveryEndpoint(jmDNS: JmDNS) : DiscoveryEndpoint {
    private val mEndpointHash = jmDNS.hashCode()

    override fun endpointHash(): Int {
        return mEndpointHash
    }

    override fun equals(other: Any?): Boolean {
        // Two endpoint objects created for the same JmDNS instance must be
        // interchangeable as map keys; identity equality used to make removal
        // and deduplication silently fail.
        return other is DiscoveryEndpoint && other.endpointHash() == mEndpointHash
    }

    override fun hashCode(): Int {
        return mEndpointHash
    }
}
