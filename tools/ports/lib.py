"""Shared by all: the ports, and where things are. docs/drawings/ports.md explains the steps."""
import sys,math,json,pickle,os
HERE=os.path.dirname(os.path.abspath(__file__)); R=os.path.dirname(os.path.dirname(HERE))   # this folder, the repository
OUT=os.environ.get('PORTS') or '/tmp/flightframe-ports'   # everything fetched and worked out: map/, r/ found, f/ chosen, b/ basins
RELEASE='2026-12-16.0'   # of Overture Maps. Old ones are deleted after some weeks: docs.overturemaps.org/release-calendar has the newest
LEAVE='USMIA USPEF USPCV USTPA USGLS USMSY USNYC USBYC USBKN USSJU USLAX USLGB USSAN USSFO USSEA'.split()   # made by hand, put.py leaves them alone
sys.path.insert(0,R+'/tools/liveries')
from ship_ports import PORTS
P={f[0]:(f[1],float(f[2]),float(f[3])) for f in (l.split('|') for l in PORTS.strip().split('\n'))}
D=OUT+'/map'; os.makedirs(D,exist_ok=True)
MOVE=dict(GBDVR=(51.1117,1.3205),BEZEE=(51.3300,3.1985),DKCPH=(55.7110,12.6180),DEHAM=(53.5385,9.9975),FRMRS=(43.3435,5.3315),FRTLN=(43.1165,5.9320),ESBIO=(43.3400,-3.0225),ESIBZ=(38.9045,1.4490),JMMBJ=(18.4597,-77.9392),BSBIM=(25.7365,-79.3045),GRCFU=(39.6265,19.9060),EGALY=(31.1895,29.8800),BSHMC=(24.577,-75.958))
for _k,_v in MOVE.items(): P[_k]=(P[_k][0],*_v)
