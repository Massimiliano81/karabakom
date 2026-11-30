# Isolated reasoning assessment

These workers read only the packaged local catalog, fixture files and configured assertion resources. They use temporary Maven projects outside the reactor. Dependency preparation needs Maven Central or a populated cache. Run measurements with JAVA_HOME pointing to JDK 27. The original workstation used Windows 11, Python 3.14.10, Maven 3.9.11, RDFLib 7.6.0, NetworkX 3.7, psutil 7.2.2 and OWLAPI 5.1.20. Use a private Python environment.

From this directory in PowerShell, with the Python environment active:

```powershell
python -m pip install rdflib==7.6.0 networkx==3.7 psutil==7.2.2
python prepare.py
python real.py
python fixtures.py
$work = Join-Path ([IO.Path]::GetTempPath()) 'karabakom-step8'
& "$env:JAVA_HOME/bin/javac" -d $work -cp (Get-Content "$work/jena/cp") JenaProbe.java
& "$env:JAVA_HOME/bin/javac" -d $work -cp (Get-Content "$work/hermit/cp") OwlProbe.java
python run.py profiles metadata transitive rdfs micro mini owl hermit elk openllet microDiscovery
python verify.py
python evidence.py
```

real.py runs the RDF inventory and emits the real probes. fixtures.py creates the schema, assertion, restriction and contradiction cases in the temporary workspace. The restricted case imports only the synthetic schema. The conflict case is used exclusively for consistency/validation. The runner gives every worker 2 GiB, four visible processors and a 120-second process deadline. Inspect stderr and partial stdout in the temporary workspace for errors. evidence.py updates the checked-in result tables from completed observations. Timing varies with hardware and load. The production build does not run or package any of these scripts.

