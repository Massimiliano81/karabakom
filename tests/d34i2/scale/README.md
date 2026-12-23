# Independent Java scale and governance qualification

Run here on Windows with Python 3.14, JAVA_HOME set to Temurin 27.0.1 and
the checkout's existing server Surefire classpath. No installation, persistent
database, remote catalog resolution, inference or production changes.

```powershell
python -B run.py > prep.csv 2> raw.txt
@('probe,case,token,postingSize,syntheticHit10,firstNs,p50Ns,p95Ns,maxNs,cpuNs,allocatedBytes') + (Get-Content raw.txt | Where-Object { $_ -like 'Q,*' }) | Set-Content query.csv
python -B governance.py
```

Preparation reports one fresh in-memory Jena graph per row,
in order in one JVM. Load includes creation or local parse, then separate
InstalledConceptIndex construction. CPU and allocated bytes cover only the
building thread during index construction. Heap delta compares used heap
after requested GC before and after indexing, with graph live. This noisy
retention estimate includes runtime initialization. No peak or TDB2 resident
memory inference is justified. The first graph pays Java warmup and the
first authentic graph pays parser initialization. Single builds give no
distribution estimate.

Queries time just posting lookup, soft preference for a fixed
synthetic parent if present, canonical IRI tie break and first ten, first
call separately from 101 warm repeats (nearest rank). CPU and allocation
cover all 102 iterations including hit checks and final timing sort.
Zero CPU may reflect clock granularity. These are posting microbenchmarks,
excluding context generation, full matcher, registration and model time.
